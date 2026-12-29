import React, { useState, useEffect, useMemo, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { signOut } from '@firebase/auth';
import { auth, db } from '../firebase';
import {
  collection,
  onSnapshot,
  doc,
  updateDoc,
  deleteDoc,
  addDoc,
  setDoc,
  arrayUnion,
  arrayRemove,
  query,
  orderBy,
  writeBatch,
  increment,
  serverTimestamp
} from 'firebase/firestore';
import { initializeApp, deleteApp } from '@firebase/app';
import { getAuth, createUserWithEmailAndPassword } from '@firebase/auth';
import { UserProfile, Room, PurchaseHistory, DeliveryOrder, UserRole } from '../types';
import Modal from '../components/Modal';
import AnimatedSelect from '../components/AnimatedSelect';
import { useToast } from '../context/ToastContext';
import { useApp } from '../App';
import Profile from './Profile';
import { GlassButton, GlassActionButton } from '@/components/liquid-glass';
import { GlassInput } from '@/components/liquid-glass/glass-input';
import { Switch } from '@/components/liquid-glass/controls/Switch';
import {
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  Building2,
  ChevronLeft,
  ChevronRight,
  Download,
  Droplets,
  Eye,
  FastForward,
  Image as ImageIcon,
  LayoutDashboard,
  LogOut,
  Menu,
  Pencil,
  Plus,
  Receipt,
  Search,
  Settings,
  Trash2,
  Truck,
  Users,
  X
} from 'lucide-react';

const firebaseConfig = {
  apiKey: 'REMOVED_FIREBASE_API_KEY',
  authDomain: 'splitbillgalonschedule.firebaseapp.com',
  projectId: 'splitbillgalonschedule',
  storageBucket: 'splitbillgalonschedule.firebasestorage.app',
  messagingSenderId: '790325290130',
  appId: '1:790325290130:web:d79d0f39bdff31bec8b24b'
};

type AdminSection = 'overview' | 'rooms' | 'users' | 'deliveries' | 'purchases' | 'settings' | 'profile';
type SortDir = 'asc' | 'desc';

const ITEMS_PER_PAGE = 10;

const sortRoomMembers = (list: UserProfile[]) =>
  [...list].sort((a, b) => ((a.turnOrder || 0) - (b.turnOrder || 0)) || a.uid.localeCompare(b.uid));

interface AdminDashboardProps {
  user: UserProfile;
  onUpdateUser?: (updated: UserProfile) => void;
  initialSection?: AdminSection;
}

const AdminDashboard: React.FC<AdminDashboardProps> = ({ user, onUpdateUser, initialSection }) => {
  const navigate = useNavigate();
  const { showToast } = useToast();
  const { settings } = useApp();

  const [section, setSection] = useState<AdminSection>(initialSection || 'overview');

  useEffect(() => {
    if (initialSection) setSection(initialSection);
  }, [initialSection]);
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const [users, setUsers] = useState<UserProfile[]>([]);
  const [rooms, setRooms] = useState<Room[]>([]);
  const [purchases, setPurchases] = useState<PurchaseHistory[]>([]);
  const [deliveryOrders, setDeliveryOrders] = useState<DeliveryOrder[]>([]);
  const [loading, setLoading] = useState(true);

  const [searchQuery, setSearchQuery] = useState('');
  const [roleFilter, setRoleFilter] = useState<'all' | UserRole>('all');
  const [statusFilter, setStatusFilter] = useState<'all' | 'aktif' | 'cuti'>('all');
  const [orderStatusFilter, setOrderStatusFilter] = useState<'all' | DeliveryOrder['status']>('all');
  const [roomFilter, setRoomFilter] = useState<string>('all');

  // Sort state per table
  const [userSort, setUserSort] = useState<{ key: 'displayName' | 'role' | 'turnOrder' | 'bypassQuota' | 'bypassDebt'; dir: SortDir }>({ key: 'displayName', dir: 'asc' });
  const [roomSort, setRoomSort] = useState<{ key: 'name' | 'members' | 'cycleCount' | 'waterStatus'; dir: SortDir }>({ key: 'name', dir: 'asc' });
  const [deliverySort, setDeliverySort] = useState<{ key: 'timestamp' | 'roomName' | 'cost' | 'status'; dir: SortDir }>({ key: 'timestamp', dir: 'desc' });
  const [purchaseSort, setPurchaseSort] = useState<{ key: 'timestamp' | 'roomName' | 'buyerName' | 'cost'; dir: SortDir }>({ key: 'timestamp', dir: 'desc' });

  const [usersPage, setUsersPage] = useState(1);
  const [roomsPage, setRoomsPage] = useState(1);
  const [ordersPage, setOrdersPage] = useState(1);
  const [purchasesPage, setPurchasesPage] = useState(1);

  const [modalMode, setModalMode] = useState<
    'edit' | 'delete' | 'create-room' | 'room-detail' | 'user-detail' | 'create-user' | 'edit-room' | 'delete-room' | null
  >(null);
  const [roomModalTab, setRoomModalTab] = useState<'members' | 'history'>('members');
  const [selectedUser, setSelectedUser] = useState<UserProfile | null>(null);
  const [selectedRoom, setSelectedRoom] = useState<Room | null>(null);

  const [previewPhotos, setPreviewPhotos] = useState<string[] | null>(null);
  const [activePreviewIdx, setActivePreviewIdx] = useState(0);

  const openProofPreview = (photos?: string[]) => {
    if (!photos || photos.length === 0) return;
    setActivePreviewIdx(0);
    setPreviewPhotos(photos);
  };

  const touchStart = useRef<number | null>(null);
  const touchEnd = useRef<number | null>(null);

  const [userFormData, setUserFormData] = useState({
    displayName: '',
    email: '',
    password: '',
    phoneNumber: '',
    bypassQuota: 3,
    maxBypassQuota: 3,
    skipCredits: 0,
    bypassDebt: 0,
    turnOrder: 0,
    role: 'student' as UserRole,
    roomId: '' as string | null,
    status: 'aktif' as 'aktif' | 'cuti'
  });
  const [roomFormData, setRoomFormData] = useState({ name: '' });
  const [actionLoading, setActionLoading] = useState(false);
  const [uploadingLogo, setUploadingLogo] = useState(false);

  const labelClass = 'text-xs font-medium text-slate-700 mb-1.5 block';

  useEffect(() => {
    const unsubUsers = onSnapshot(collection(db, 'users'), (snapshot) => {
      setUsers(snapshot.docs.map(d => ({ ...d.data(), uid: d.id } as UserProfile)));
      setLoading(false);
    });
    const unsubRooms = onSnapshot(collection(db, 'rooms'), (snapshot) => {
      setRooms(snapshot.docs.map(d => ({ ...d.data(), id: d.id } as Room)));
    });
    const unsubPurchases = onSnapshot(query(collection(db, 'purchases'), orderBy('timestamp', 'desc')), (snapshot) => {
      setPurchases(snapshot.docs.map(d => {
        const data = d.data();
        const photoUrls = Array.isArray(data.photoUrls) ? data.photoUrls : (data.photoUrl ? [data.photoUrl] : []);
        const deliveryProofUrls = Array.isArray(data.deliveryProofUrls) ? data.deliveryProofUrls : [];
        return { ...data, id: d.id, photoUrls, deliveryProofUrls } as PurchaseHistory;
      }));
    });
    const unsubDeliveries = onSnapshot(query(collection(db, 'delivery_orders'), orderBy('timestamp', 'desc')), (snapshot) => {
      setDeliveryOrders(snapshot.docs.map(d => {
        const data = d.data();
        const photoUrls = Array.isArray(data.photoUrls) ? data.photoUrls : [];
        const deliveryProofUrls = Array.isArray(data.deliveryProofUrls) ? data.deliveryProofUrls : [];
        return { ...data, id: d.id, photoUrls, deliveryProofUrls } as DeliveryOrder;
      }));
    });
    return () => {
      unsubUsers();
      unsubRooms();
      unsubPurchases();
      unsubDeliveries();
    };
  }, []);

  useEffect(() => {
    if (selectedRoom) {
      const updated = rooms.find(r => r.id === selectedRoom.id);
      if (updated) setSelectedRoom(updated);
    }
  }, [rooms]);

  useEffect(() => {
    if (selectedUser && modalMode === 'user-detail') {
      const updated = users.find(u => u.uid === selectedUser.uid);
      if (updated) setSelectedUser(updated);
    }
  }, [users, modalMode]);

  useEffect(() => {
    setUsersPage(1);
    setRoomsPage(1);
    setOrdersPage(1);
    setPurchasesPage(1);
  }, [searchQuery, section, roleFilter, statusFilter, orderStatusFilter, roomFilter]);

  const toMillis = (ts: any): number => {
    if (!ts) return 0;
    if (typeof ts.toMillis === 'function') return ts.toMillis();
    if (ts.seconds) return ts.seconds * 1000;
    return 0;
  };

  const formatDate = (ts: any) => {
    if (!ts) return 'Baru saja';
    const date = ts.toDate ? ts.toDate() : new Date(ts.seconds * 1000);
    return date.toLocaleString('id-ID', { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });
  };

  const getActiveMember = (room: Room) => {
    const roomMembers = sortRoomMembers(users.filter(u => u.roomId === room.id));
    if (roomMembers.length === 0) return null;
    const safeIdx = (((room.currentTurnIndex || 0) % roomMembers.length) + roomMembers.length) % roomMembers.length;
    return roomMembers[safeIdx];
  };

  // Analytics
  const analytics = useMemo(() => {
    const students = users.filter(u => u.role === 'student');
    const activeStudents = students.filter(u => u.status !== 'cuti').length;
    const cutiStudents = students.filter(u => u.status === 'cuti').length;
    const couriers = users.filter(u => u.role === 'tukang_galon');
    const onlineCouriers = couriers.filter(u => u.isOnline).length;
    const emptyRooms = rooms.filter(r => r.waterStatus === 'empty').length;
    const activeDeliveries = deliveryOrders.filter(o => ['pending', 'processing', 'delivered'].includes(o.status)).length;
    const totalDebt = users.reduce((acc, u) => acc + (u.bypassDebt || 0), 0);

    const now = new Date();
    const monthPurchases = purchases.filter(p => {
      if (!p.timestamp) return false;
      const d = p.timestamp.toDate ? p.timestamp.toDate() : new Date(p.timestamp.seconds * 1000);
      return d.getMonth() === now.getMonth() && d.getFullYear() === now.getFullYear();
    });
    const monthSpend = monthPurchases.reduce((acc, p) => acc + (p.cost || 0), 0);
    const totalSpend = purchases.reduce((acc, p) => acc + (p.cost || 0), 0);

    const monthlySeries: { key: string; label: string; spend: number; count: number }[] = [];
    for (let i = 5; i >= 0; i--) {
      const dt = new Date(now.getFullYear(), now.getMonth() - i, 1);
      monthlySeries.push({
        key: `${dt.getFullYear()}-${dt.getMonth()}`,
        label: dt.toLocaleString('id-ID', { month: 'short' }),
        spend: 0,
        count: 0
      });
    }
    purchases.forEach(p => {
      if (!p.timestamp) return;
      const d = p.timestamp.toDate ? p.timestamp.toDate() : new Date(p.timestamp.seconds * 1000);
      const bucket = monthlySeries.find(b => b.key === `${d.getFullYear()}-${d.getMonth()}`);
      if (bucket) {
        bucket.spend += p.cost || 0;
        bucket.count += 1;
      }
    });
    const maxMonthSpend = Math.max(1, ...monthlySeries.map(m => m.spend));

    const buyerMap: Record<string, { name: string; count: number; spend: number }> = {};
    purchases.forEach(p => {
      const k = p.buyerUid || p.buyerName;
      if (!buyerMap[k]) buyerMap[k] = { name: p.buyerName || 'Anonim', count: 0, spend: 0 };
      buyerMap[k].count += 1;
      buyerMap[k].spend += p.cost || 0;
    });
    const topBuyers = Object.values(buyerMap).sort((a, b) => b.count - a.count).slice(0, 5);

    return {
      totalUsers: users.length,
      activeStudents,
      cutiStudents,
      couriersCount: couriers.length,
      onlineCouriers,
      totalRooms: rooms.length,
      emptyRooms,
      totalGallons: purchases.length,
      monthGallons: monthPurchases.length,
      monthSpend,
      totalSpend,
      activeDeliveries,
      totalDebt,
      monthlySeries,
      maxMonthSpend,
      topBuyers
    };
  }, [users, rooms, purchases, deliveryOrders]);

  // Actions
  const handleLogout = async () => {
    try {
      await signOut(auth);
      navigate('/login');
    } catch (err) {
      console.error(err);
    }
  };

  const compressLogo = (file: File): Promise<string> =>
    new Promise((resolve) => {
      const reader = new FileReader();
      reader.onload = (event) => {
        const img = new Image();
        img.src = event.target?.result as string;
        img.onload = () => {
          const canvas = document.createElement('canvas');
          const MAX_SIZE = 400;
          let width = img.width;
          let height = img.height;
          if (width > height) {
            if (width > MAX_SIZE) { height *= MAX_SIZE / width; width = MAX_SIZE; }
          } else {
            if (height > MAX_SIZE) { width *= MAX_SIZE / height; height = MAX_SIZE; }
          }
          canvas.width = width;
          canvas.height = height;
          const ctx = canvas.getContext('2d');
          if (ctx) {
            ctx.drawImage(img, 0, 0, width, height);
            resolve(canvas.toDataURL('image/png', 0.8));
          }
        };
      };
      reader.readAsDataURL(file);
    });

  const handleLogoUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploadingLogo(true);
    try {
      const base64 = await compressLogo(file);
      await setDoc(doc(db, 'settings', 'global'), { logoUrl: base64 }, { merge: true });
      showToast('Logo aplikasi berhasil diperbarui');
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setUploadingLogo(false);
    }
  };

  const handleResetLogo = async () => {
    if (!confirm('Reset logo ke default?')) return;
    setActionLoading(true);
    try {
      await updateDoc(doc(db, 'settings', 'global'), { logoUrl: null });
      showToast('Logo dikembalikan ke default');
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const toggleWANotifications = async (newValue: boolean) => {
    setActionLoading(true);
    try {
      await setDoc(doc(db, 'settings', 'global'), { isWANotificationsEnabled: newValue }, { merge: true });
      showToast(`Notifikasi WhatsApp ${newValue ? 'diaktifkan' : 'dinonaktifkan'}`);
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleBulkResetBypassQuota = async () => {
    if (!confirm('Reset kuota bypass semua siswa ke batas maksimum?')) return;
    setActionLoading(true);
    try {
      const batch = writeBatch(db);
      const students = users.filter(u => u.role === 'student');
      const monthKey = `${new Date().getFullYear()}-${new Date().getMonth() + 1}`;
      students.forEach(s => {
        batch.update(doc(db, 'users', s.uid), {
          bypassQuota: s.maxBypassQuota || 3,
          lastQuotaReset: monthKey
        });
      });
      await batch.commit();
      showToast(`Kuota bypass ${students.length} siswa berhasil direset`);
    } catch (err: any) {
      showToast(err.message, 'error');
      throw err;
    } finally {
      setActionLoading(false);
    }
  };

  const handleBulkResetWaterStatus = async () => {
    if (!confirm('Ubah status air semua kamar menjadi Tersedia?')) return;
    setActionLoading(true);
    try {
      const batch = writeBatch(db);
      rooms.forEach(r => {
        batch.update(doc(db, 'rooms', r.id), {
          waterStatus: 'available',
          waterReportedBy: null,
          waterReportedAt: null
        });
      });
      await batch.commit();
      showToast(`Status air ${rooms.length} kamar diset ke Tersedia`);
    } catch (err: any) {
      showToast(err.message, 'error');
      throw err;
    } finally {
      setActionLoading(false);
    }
  };

  const forceAdvanceTurn = async (room: Room) => {
    const roomMembers = sortRoomMembers(users.filter(u => u.roomId === room.id));
    if (roomMembers.length === 0) return;
    setActionLoading(true);
    try {
      const currentIdx = (((room.currentTurnIndex || 0) % roomMembers.length) + roomMembers.length) % roomMembers.length;
      let nextIdx = (currentIdx + 1) % roomMembers.length;
      let loops = 0;
      while (roomMembers[nextIdx].status === 'cuti' && loops < roomMembers.length) {
        nextIdx = (nextIdx + 1) % roomMembers.length;
        loops++;
      }
      await updateDoc(doc(db, 'rooms', room.id), {
        currentTurnIndex: nextIdx,
        lastBypasserUid: null
      });
      showToast(`Giliran ${room.name} maju ke ${roomMembers[nextIdx].displayName}`);
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleMarkWaterAvailable = async (room: Room) => {
    try {
      await updateDoc(doc(db, 'rooms', room.id), {
        waterStatus: 'available',
        waterReportedBy: null,
        waterReportedAt: null
      });
      showToast(`Air ${room.name} ditandai tersedia`);
    } catch (err: any) {
      showToast(err.message, 'error');
    }
  };

  const handleAdminForceCompleteOrder = async (order: DeliveryOrder) => {
    if (!confirm(`Tandai pesanan kamar ${order.roomName} sebagai selesai?`)) return;
    try {
      await updateDoc(doc(db, 'delivery_orders', order.id), {
        status: 'completed',
        completedAt: serverTimestamp()
      });
      if (order.roomId) {
        await updateDoc(doc(db, 'rooms', order.roomId), {
          waterStatus: 'available',
          waterReportedBy: null,
          waterReportedAt: null
        });
      }
      showToast(`Pesanan ${order.roomName} diselesaikan`);
    } catch (err: any) {
      showToast(err.message, 'error');
    }
  };

  const handleAdminCancelOrder = async (order: DeliveryOrder) => {
    if (!confirm(`Batalkan pesanan kurir untuk ${order.roomName}?`)) return;
    try {
      await updateDoc(doc(db, 'delivery_orders', order.id), {
        status: 'cancelled',
        cancelReason: 'Dibatalkan oleh Admin'
      });
      showToast(`Pesanan ${order.roomName} dibatalkan`);
    } catch (err: any) {
      showToast(err.message, 'error');
    }
  };

  const handleDeletePurchase = async (purchase: PurchaseHistory) => {
    if (!confirm(`Hapus catatan pembelian ${purchase.buyerName} (Rp ${(purchase.cost || 0).toLocaleString()})?`)) return;
    try {
      await deleteDoc(doc(db, 'purchases', purchase.id));
      showToast('Catatan pembelian dihapus');
    } catch (err: any) {
      showToast(err.message, 'error');
    }
  };

  const handleExportCSV = () => {
    const rows = [
      ['Tanggal', 'Kamar', 'Pembeli', 'Biaya (Rp)', 'Jenis Galon', 'Sumber Dana', 'Pelunasan Utang', 'Catatan']
    ];
    filteredPurchases.forEach(p => {
      rows.push([
        formatDate(p.timestamp),
        p.roomName || '',
        p.buyerName || '',
        String(p.cost || 0),
        p.gallonType || 'isi_ulang',
        p.paymentMethod || 'pribadi',
        p.isDebtPayment ? 'Ya' : 'Tidak',
        (p.description || '').replace(/[\r\n,]+/g, ' ')
      ]);
    });
    const csv = rows.map(r => r.map(v => `"${String(v).replace(/"/g, '""')}"`).join(',')).join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `galon-asrama-transaksi-${new Date().toISOString().slice(0, 10)}.csv`;
    a.click();
    URL.revokeObjectURL(url);
    showToast('File CSV berhasil diunduh');
  };

  const advanceTurnIfNeeded = async (targetUid: string, targetRoomId: string | null) => {
    if (!targetRoomId) return;
    const room = rooms.find(r => r.id === targetRoomId);
    if (!room) return;
    const roomMembers = sortRoomMembers(users.filter(u => u.roomId === targetRoomId));
    if (roomMembers.length === 0) return;
    const currentIdx = (((room.currentTurnIndex || 0) % roomMembers.length) + roomMembers.length) % roomMembers.length;
    if (roomMembers[currentIdx]?.uid !== targetUid) return;

    let nextIndex = (currentIdx + 1) % roomMembers.length;
    let loopCount = 0;
    while (loopCount < roomMembers.length) {
      const nextUser = roomMembers[nextIndex];
      const isNextUserCuti = nextUser.uid === targetUid ? true : (nextUser.status === 'cuti');
      if (!isNextUserCuti && nextUser.skipCredits <= 0) break;
      if (!isNextUserCuti && nextUser.skipCredits > 0) {
        await updateDoc(doc(db, 'users', nextUser.uid), { skipCredits: increment(-1) });
      }
      nextIndex = (nextIndex + 1) % roomMembers.length;
      loopCount++;
    }
    if (loopCount < roomMembers.length) {
      await updateDoc(doc(db, 'rooms', room.id), { currentTurnIndex: nextIndex });
    }
  };

  const handleQuickToggleStatus = async (u: UserProfile) => {
    const newStatus = u.status === 'cuti' ? 'aktif' : 'cuti';
    try {
      await updateDoc(doc(db, 'users', u.uid), { status: newStatus });
      if (newStatus === 'cuti') await advanceTurnIfNeeded(u.uid, u.roomId);
      showToast(`${u.displayName} sekarang ${newStatus}`);
    } catch (err: any) {
      showToast(err.message, 'error');
    }
  };

  const handleQuickSettleDebt = async (u: UserProfile) => {
    if ((u.bypassDebt || 0) <= 0) return;
    if (!confirm(`Kurangi 1 utang galon milik ${u.displayName}?`)) return;
    try {
      await updateDoc(doc(db, 'users', u.uid), { bypassDebt: increment(-1) });
      showToast(`Utang ${u.displayName} dikurangi 1`);
    } catch (err: any) {
      showToast(err.message, 'error');
    }
  };

  const handleCreateUser = async (e: React.FormEvent) => {
    e.preventDefault();
    setActionLoading(true);
    const tempApp = initializeApp(firebaseConfig, `temp-${Date.now()}`);
    try {
      const tempAuth = getAuth(tempApp);
      const { user: newUser } = await createUserWithEmailAndPassword(tempAuth, userFormData.email.trim(), userFormData.password);
      const profileData: UserProfile = {
        uid: newUser.uid,
        email: userFormData.email.trim(),
        displayName: userFormData.displayName,
        role: userFormData.role,
        phoneNumber: userFormData.phoneNumber,
        bypassQuota: Number(userFormData.bypassQuota),
        maxBypassQuota: Number(userFormData.maxBypassQuota),
        skipCredits: Number(userFormData.skipCredits),
        bypassDebt: Number(userFormData.bypassDebt),
        turnOrder: Number(userFormData.turnOrder),
        roomId: userFormData.roomId === '' ? null : userFormData.roomId,
        lastQuotaReset: `${new Date().getFullYear()}-${new Date().getMonth() + 1}`,
        status: userFormData.status
      };
      await setDoc(doc(db, 'users', newUser.uid), profileData);
      if (profileData.roomId) {
        await updateDoc(doc(db, 'rooms', profileData.roomId), { memberUids: arrayUnion(newUser.uid) });
      }
      showToast(`Akun ${profileData.displayName} dibuat`);
      setModalMode(null);
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      await deleteApp(tempApp);
      setActionLoading(false);
    }
  };

  const handleUpdateUser = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedUser) return;
    setActionLoading(true);
    try {
      const oldRoomId = selectedUser.roomId;
      const newRoomId = userFormData.roomId === '' ? null : userFormData.roomId;
      const oldStatus = selectedUser.status || 'aktif';
      const newStatus = userFormData.status;
      const isRoomChanged = oldRoomId !== newRoomId;

      const updateData: any = {
        displayName: userFormData.displayName,
        phoneNumber: userFormData.phoneNumber,
        bypassQuota: Number(userFormData.bypassQuota),
        maxBypassQuota: Number(userFormData.maxBypassQuota),
        skipCredits: Number(userFormData.skipCredits),
        bypassDebt: Number(userFormData.bypassDebt),
        turnOrder: Number(userFormData.turnOrder),
        role: userFormData.role,
        roomId: newRoomId,
        status: newStatus
      };

      if (isRoomChanged) {
        updateData.skipCredits = 0;
        updateData.bypassDebt = 0;
        updateData.bypassQuota = Number(userFormData.maxBypassQuota) || 3;
      }

      if (oldRoomId && oldRoomId !== newRoomId) {
        await updateDoc(doc(db, 'rooms', oldRoomId), { memberUids: arrayRemove(selectedUser.uid) });
      }
      if (newRoomId && newRoomId !== oldRoomId) {
        await updateDoc(doc(db, 'rooms', newRoomId), { memberUids: arrayUnion(selectedUser.uid) });
      }

      await updateDoc(doc(db, 'users', selectedUser.uid), updateData);

      if (oldStatus !== 'cuti' && newStatus === 'cuti' && !isRoomChanged) {
        await advanceTurnIfNeeded(selectedUser.uid, newRoomId);
      }

      showToast(isRoomChanged ? 'Profil diperbarui & statistik direset karena pindah kamar' : 'Profil pengguna diperbarui');
      setModalMode(null);
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleDeleteUser = async () => {
    if (!selectedUser) return;
    setActionLoading(true);
    try {
      if (selectedUser.roomId) {
        await updateDoc(doc(db, 'rooms', selectedUser.roomId), { memberUids: arrayRemove(selectedUser.uid) });
      }
      await deleteDoc(doc(db, 'users', selectedUser.uid));
      showToast(`Akun ${selectedUser.displayName} dihapus`);
      setModalMode(null);
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleCreateRoom = async (e: React.FormEvent) => {
    e.preventDefault();
    setActionLoading(true);
    try {
      await addDoc(collection(db, 'rooms'), {
        name: roomFormData.name,
        currentTurnIndex: 0,
        memberUids: [],
        cycleCount: 0,
        waterStatus: 'available'
      });
      setModalMode(null);
      setRoomFormData({ name: '' });
      showToast('Kamar berhasil dibuat');
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleUpdateRoom = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedRoom) return;
    setActionLoading(true);
    try {
      await updateDoc(doc(db, 'rooms', selectedRoom.id), { name: roomFormData.name });
      showToast('Nama kamar diperbarui');
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleDeleteRoom = async () => {
    if (!selectedRoom) return;
    setActionLoading(true);
    try {
      const batch = writeBatch(db);
      (selectedRoom.memberUids || []).forEach(uid => {
        batch.update(doc(db, 'users', uid), { roomId: null });
      });
      batch.delete(doc(db, 'rooms', selectedRoom.id));
      await batch.commit();
      setModalMode(null);
      showToast('Kamar berhasil dihapus');
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const toggleRoomMember = async (userUid: string, action: 'add' | 'remove') => {
    if (!selectedRoom) return;
    setActionLoading(true);
    try {
      if (action === 'add') {
        const targetUser = users.find(u => u.uid === userUid);
        const existingMembers = users.filter(u => u.roomId === selectedRoom.id);
        const nextTurnOrder = existingMembers.reduce((max, u) => Math.max(max, u.turnOrder || 0), 0) + 1;
        await updateDoc(doc(db, 'rooms', selectedRoom.id), { memberUids: arrayUnion(userUid) });
        await updateDoc(doc(db, 'users', userUid), {
          roomId: selectedRoom.id,
          skipCredits: 0,
          bypassDebt: 0,
          bypassQuota: targetUser?.maxBypassQuota || 3,
          turnOrder: nextTurnOrder
        });
        showToast('Penghuni ditambahkan');
      } else {
        await updateDoc(doc(db, 'rooms', selectedRoom.id), { memberUids: arrayRemove(userUid), currentTurnIndex: 0 });
        await updateDoc(doc(db, 'users', userUid), { roomId: null });
        showToast('Penghuni dikeluarkan');
      }
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleReorderMember = async (roomMembers: UserProfile[], idx: number, direction: 'up' | 'down') => {
    if (!selectedRoom) return;
    const swapIdx = direction === 'up' ? idx - 1 : idx + 1;
    if (swapIdx < 0 || swapIdx >= roomMembers.length) return;
    setActionLoading(true);
    try {
      const reordered = [...roomMembers];
      const temp = reordered[idx];
      reordered[idx] = reordered[swapIdx];
      reordered[swapIdx] = temp;

      const batch = writeBatch(db);
      reordered.forEach((m, i) => {
        batch.update(doc(db, 'users', m.uid), { turnOrder: i + 1 });
      });
      const currentActiveUid =
        roomMembers[(((selectedRoom.currentTurnIndex || 0) % roomMembers.length) + roomMembers.length) % roomMembers.length]?.uid;
      const newActiveIdx = reordered.findIndex(m => m.uid === currentActiveUid);
      if (newActiveIdx !== -1) {
        batch.update(doc(db, 'rooms', selectedRoom.id), { currentTurnIndex: newActiveIdx });
      }
      await batch.commit();
      showToast('Urutan giliran diperbarui');
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleSetTurnIndex = async (idx: number, memberName: string) => {
    if (!selectedRoom) return;
    setActionLoading(true);
    try {
      await updateDoc(doc(db, 'rooms', selectedRoom.id), {
        currentTurnIndex: idx,
        lastBypasserUid: null
      });
      showToast(`Giliran ${selectedRoom.name} diset ke ${memberName}`);
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const openUserAction = (target: UserProfile, mode: 'edit' | 'delete' | 'user-detail') => {
    setSelectedUser(target);
    setModalMode(mode);
    if (mode === 'edit') {
      setUserFormData({
        displayName: target.displayName,
        email: target.email,
        password: '',
        phoneNumber: target.phoneNumber || '',
        bypassQuota: target.bypassQuota || 0,
        maxBypassQuota: target.maxBypassQuota || 3,
        skipCredits: target.skipCredits || 0,
        bypassDebt: target.bypassDebt || 0,
        turnOrder: target.turnOrder || 0,
        role: target.role,
        roomId: target.roomId || '',
        status: target.status || 'aktif'
      });
    }
  };

  const openRoomAction = (room: Room, mode: 'room-detail' | 'edit-room' | 'delete-room') => {
    setSelectedRoom(room);
    if (mode === 'room-detail') setRoomModalTab('members');
    if (mode === 'edit-room') setRoomFormData({ name: room.name });
    setModalMode(mode);
  };

  // Filtered & sorted collections
  const filteredUsers = useMemo(() => {
    const q = searchQuery.toLowerCase();
    const list = users.filter(u => {
      const matchSearch = u.displayName.toLowerCase().includes(q) || u.email.toLowerCase().includes(q);
      const matchRole = roleFilter === 'all' || u.role === roleFilter;
      const matchStatus = statusFilter === 'all' || (statusFilter === 'cuti' ? u.status === 'cuti' : u.status !== 'cuti');
      return matchSearch && matchRole && matchStatus;
    });
    const mult = userSort.dir === 'asc' ? 1 : -1;
    return [...list].sort((a, b) => {
      if (userSort.key === 'displayName') return a.displayName.localeCompare(b.displayName) * mult;
      if (userSort.key === 'role') return a.role.localeCompare(b.role) * mult;
      if (userSort.key === 'turnOrder') return ((a.turnOrder || 0) - (b.turnOrder || 0)) * mult;
      if (userSort.key === 'bypassQuota') return ((a.bypassQuota || 0) - (b.bypassQuota || 0)) * mult;
      return ((a.bypassDebt || 0) - (b.bypassDebt || 0)) * mult;
    });
  }, [users, searchQuery, roleFilter, statusFilter, userSort]);

  const filteredRooms = useMemo(() => {
    const list = rooms.filter(r => r.name.toLowerCase().includes(searchQuery.toLowerCase()));
    const mult = roomSort.dir === 'asc' ? 1 : -1;
    return [...list].sort((a, b) => {
      if (roomSort.key === 'name') return a.name.localeCompare(b.name) * mult;
      if (roomSort.key === 'members') return ((a.memberUids?.length || 0) - (b.memberUids?.length || 0)) * mult;
      if (roomSort.key === 'cycleCount') return ((a.cycleCount || 0) - (b.cycleCount || 0)) * mult;
      return (a.waterStatus || 'available').localeCompare(b.waterStatus || 'available') * mult;
    });
  }, [rooms, searchQuery, roomSort]);

  const filteredDeliveries = useMemo(() => {
    const q = searchQuery.toLowerCase();
    const list = deliveryOrders.filter(o => {
      const matchSearch =
        (o.roomName || '').toLowerCase().includes(q) ||
        (o.buyerName || '').toLowerCase().includes(q) ||
        (o.tukangGalonName || '').toLowerCase().includes(q);
      const matchStatus = orderStatusFilter === 'all' || o.status === orderStatusFilter;
      const matchRoom = roomFilter === 'all' || o.roomId === roomFilter;
      return matchSearch && matchStatus && matchRoom;
    });
    const mult = deliverySort.dir === 'asc' ? 1 : -1;
    return [...list].sort((a, b) => {
      if (deliverySort.key === 'timestamp') return (toMillis(a.timestamp) - toMillis(b.timestamp)) * mult;
      if (deliverySort.key === 'roomName') return (a.roomName || '').localeCompare(b.roomName || '') * mult;
      if (deliverySort.key === 'cost') return ((a.cost || 0) - (b.cost || 0)) * mult;
      return (a.status || '').localeCompare(b.status || '') * mult;
    });
  }, [deliveryOrders, searchQuery, orderStatusFilter, roomFilter, deliverySort]);

  const filteredPurchases = useMemo(() => {
    const q = searchQuery.toLowerCase();
    const list = purchases.filter(p => {
      const matchSearch =
        (p.roomName || '').toLowerCase().includes(q) ||
        (p.buyerName || '').toLowerCase().includes(q) ||
        (p.description || '').toLowerCase().includes(q);
      const matchRoom = roomFilter === 'all' || p.roomId === roomFilter;
      return matchSearch && matchRoom;
    });
    const mult = purchaseSort.dir === 'asc' ? 1 : -1;
    return [...list].sort((a, b) => {
      if (purchaseSort.key === 'timestamp') return (toMillis(a.timestamp) - toMillis(b.timestamp)) * mult;
      if (purchaseSort.key === 'roomName') return (a.roomName || '').localeCompare(b.roomName || '') * mult;
      if (purchaseSort.key === 'buyerName') return (a.buyerName || '').localeCompare(b.buyerName || '') * mult;
      return ((a.cost || 0) - (b.cost || 0)) * mult;
    });
  }, [purchases, searchQuery, roomFilter, purchaseSort]);

  const totalUserPages = Math.ceil(filteredUsers.length / ITEMS_PER_PAGE);
  const paginatedUsers = filteredUsers.slice((usersPage - 1) * ITEMS_PER_PAGE, usersPage * ITEMS_PER_PAGE);

  const totalRoomPages = Math.ceil(filteredRooms.length / ITEMS_PER_PAGE);
  const paginatedRooms = filteredRooms.slice((roomsPage - 1) * ITEMS_PER_PAGE, roomsPage * ITEMS_PER_PAGE);

  const totalOrderPages = Math.ceil(filteredDeliveries.length / ITEMS_PER_PAGE);
  const paginatedDeliveries = filteredDeliveries.slice((ordersPage - 1) * ITEMS_PER_PAGE, ordersPage * ITEMS_PER_PAGE);

  const totalPurchasePages = Math.ceil(filteredPurchases.length / ITEMS_PER_PAGE);
  const paginatedPurchases = filteredPurchases.slice((purchasesPage - 1) * ITEMS_PER_PAGE, purchasesPage * ITEMS_PER_PAGE);

  const toggleSort = <T extends string>(
    current: { key: T; dir: SortDir },
    key: T,
    setter: React.Dispatch<React.SetStateAction<{ key: T; dir: SortDir }>>
  ) => {
    setter(current.key === key ? { key, dir: current.dir === 'asc' ? 'desc' : 'asc' } : { key, dir: 'asc' });
  };

  const SortButton = ({ label, active, dir, onClick, align = 'left' }: { label: string; active: boolean; dir: SortDir; onClick: () => void; align?: 'left' | 'right' }) => (
    <button
      type="button"
      onClick={onClick}
      className={`inline-flex items-center gap-1 hover:text-slate-900 transition-colors cursor-pointer ${align === 'right' ? 'flex-row-reverse' : ''}`}
    >
      <span>{label}</span>
      {active ? (
        dir === 'asc' ? <ArrowUp className="w-3 h-3 text-blue-600" /> : <ArrowDown className="w-3 h-3 text-blue-600" />
      ) : (
        <ArrowUpDown className="w-3 h-3 opacity-40" />
      )}
    </button>
  );

  const PaginationBar = ({ current, total, totalItems, onChange }: { current: number; total: number; totalItems: number; onChange: (p: number) => void }) => {
    if (totalItems === 0) return null;
    const start = (current - 1) * ITEMS_PER_PAGE + 1;
    const end = Math.min(totalItems, current * ITEMS_PER_PAGE);
    return (
      <div className="flex items-center justify-between px-4 py-3 border-t border-slate-100 bg-white rounded-b-xl text-xs text-slate-500">
        <span className="tabular-nums">
          Menampilkan <strong className="text-slate-700 font-medium">{start}-{end}</strong> dari <strong className="text-slate-700 font-medium">{totalItems}</strong>
        </span>
        {total > 1 && (
          <div className="flex items-center gap-1.5">
            <button
              type="button"
              disabled={current === 1}
              onClick={() => onChange(Math.max(1, current - 1))}
              className="h-7 w-7 rounded-md border border-slate-200 flex items-center justify-center text-slate-600 hover:bg-slate-50 disabled:opacity-40 cursor-pointer"
              aria-label="Sebelumnya"
            >
              <ChevronLeft className="w-4 h-4" />
            </button>
            <span className="px-2 tabular-nums font-medium text-slate-700">
              {current} / {total}
            </span>
            <button
              type="button"
              disabled={current === total}
              onClick={() => onChange(Math.min(total, current + 1))}
              className="h-7 w-7 rounded-md border border-slate-200 flex items-center justify-center text-slate-600 hover:bg-slate-50 disabled:opacity-40 cursor-pointer"
              aria-label="Berikutnya"
            >
              <ChevronRight className="w-4 h-4" />
            </button>
          </div>
        )}
      </div>
    );
  };

  const StatusDot = ({ color, label }: { color: 'emerald' | 'amber' | 'rose' | 'blue' | 'slate'; label: string }) => {
    const dot = {
      emerald: 'bg-emerald-500',
      amber: 'bg-amber-500',
      rose: 'bg-rose-500',
      blue: 'bg-blue-600',
      slate: 'bg-slate-400'
    }[color];
    const text = {
      emerald: 'text-emerald-700',
      amber: 'text-amber-700',
      rose: 'text-rose-700',
      blue: 'text-blue-700',
      slate: 'text-slate-600'
    }[color];
    return (
      <span className={`inline-flex items-center gap-1.5 text-xs font-medium ${text}`}>
        <span className={`h-1.5 w-1.5 rounded-full ${dot}`} />
        {label}
      </span>
    );
  };

  const deliveryDot = (status: DeliveryOrder['status']) => {
    switch (status) {
      case 'pending': return <StatusDot color="amber" label="Menunggu" />;
      case 'processing': return <StatusDot color="blue" label="Diantar" />;
      case 'delivered': return <StatusDot color="blue" label="Sampai" />;
      case 'completed': return <StatusDot color="emerald" label="Selesai" />;
      case 'cancelled': return <StatusDot color="rose" label="Batal" />;
      default: return <StatusDot color="slate" label={status} />;
    }
  };

  const sectionMeta: Record<AdminSection, { title: string; subtitle: string }> = {
    overview: { title: 'Ringkasan', subtitle: 'Pantau status kamar, pengeluaran, dan pesanan aktif' },
    rooms: { title: 'Kamar', subtitle: 'Kelola daftar kamar, penghuni, dan urutan giliran' },
    users: { title: 'Pengguna', subtitle: 'Kelola akun penghuni, kurir, kuota bypass, dan utang' },
    deliveries: { title: 'Pesanan Kurir', subtitle: 'Pantau dan tindak lanjuti pengantaran galon' },
    purchases: { title: 'Riwayat Pembelian', subtitle: 'Arsip transaksi dan bukti foto pembelian galon' },
    settings: { title: 'Pengaturan', subtitle: 'Branding aplikasi, notifikasi WhatsApp, dan pemeliharaan' },
    profile: { title: 'Profil Akun', subtitle: 'Kelola informasi pribadi dan keamanan kata sandi akun admin' }
  };

  const navGroups: { label: string; items: { id: AdminSection; label: string; icon: React.ReactNode; count?: number }[] }[] = [
    {
      label: 'Utama',
      items: [
        { id: 'overview', label: 'Ringkasan', icon: <LayoutDashboard className="w-4 h-4" /> },
        { id: 'rooms', label: 'Kamar', icon: <Building2 className="w-4 h-4" />, count: rooms.length },
        { id: 'users', label: 'Pengguna', icon: <Users className="w-4 h-4" />, count: users.length }
      ]
    },
    {
      label: 'Operasional',
      items: [
        { id: 'deliveries', label: 'Pesanan kurir', icon: <Truck className="w-4 h-4" />, count: analytics.activeDeliveries || undefined },
        { id: 'purchases', label: 'Riwayat pembelian', icon: <Receipt className="w-4 h-4" />, count: purchases.length },
        { id: 'settings', label: 'Pengaturan', icon: <Settings className="w-4 h-4" /> }
      ]
    }
  ];

  const onTouchStart = (e: React.TouchEvent) => { touchStart.current = e.targetTouches[0].clientX; };
  const onTouchMove = (e: React.TouchEvent) => { touchEnd.current = e.targetTouches[0].clientX; };
  const onTouchEnd = () => {
    if (!touchStart.current || !touchEnd.current || !previewPhotos) return;
    const distance = touchStart.current - touchEnd.current;
    if (distance > 50) setActivePreviewIdx(prev => (prev + 1) % previewPhotos.length);
    if (distance < -50) setActivePreviewIdx(prev => (prev - 1 + previewPhotos.length) % previewPhotos.length);
  };

  const selectNav = (id: AdminSection) => {
    setSection(id);
    setSearchQuery('');
    setSidebarOpen(false);
  };

  const sidebarContent = (
    <div className="flex flex-col h-full bg-white border-r border-slate-200 w-60">
      <div className="h-14 px-4 flex items-center justify-between border-b border-slate-100 shrink-0">
        <div className="flex items-center gap-2.5">
          <div className="h-8 w-8 rounded-lg bg-blue-600 text-white flex items-center justify-center overflow-hidden shrink-0">
            {settings?.logoUrl ? (
              <img src={settings.logoUrl} className="w-full h-full object-contain bg-white p-0.5" alt="Logo" />
            ) : (
              <Droplets className="w-4 h-4" />
            )}
          </div>
          <div className="leading-tight">
            <p className="text-sm font-semibold text-slate-900">GalonAsrama</p>
            <p className="text-[11px] text-slate-500">Admin</p>
          </div>
        </div>
        <button
          type="button"
          onClick={() => setSidebarOpen(false)}
          className="lg:hidden h-8 w-8 rounded-lg flex items-center justify-center text-slate-500 hover:bg-slate-100"
          aria-label="Tutup menu"
        >
          <X className="w-4 h-4" />
        </button>
      </div>

      <nav className="flex-1 overflow-y-auto px-3 py-4 space-y-6">
        {navGroups.map(group => (
          <div key={group.label}>
            <p className="px-2.5 mb-2 text-[11px] font-medium text-slate-400">{group.label}</p>
            <div className="space-y-0.5">
              {group.items.map(item => {
                const active = section === item.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => selectNav(item.id)}
                    className={`w-full h-9 px-2.5 rounded-lg flex items-center justify-between text-sm transition-colors cursor-pointer ${
                      active
                        ? 'bg-slate-100 text-slate-900 font-medium'
                        : 'text-slate-600 hover:bg-slate-50 hover:text-slate-900 font-normal'
                    }`}
                  >
                    <span className="flex items-center gap-2.5 truncate">
                      <span className={active ? 'text-blue-600' : 'text-slate-400'}>{item.icon}</span>
                      <span className="truncate">{item.label}</span>
                    </span>
                    {typeof item.count === 'number' && (
                      <span className="text-[11px] tabular-nums text-slate-400">{item.count}</span>
                    )}
                  </button>
                );
              })}
            </div>
          </div>
        ))}
      </nav>

      <div className="p-3 border-t border-slate-100 space-y-1 shrink-0">
        <button
          type="button"
          onClick={() => selectNav('profile')}
          className={`w-full flex items-center gap-2.5 px-2.5 py-2 rounded-lg text-left transition-colors cursor-pointer ${
            section === 'profile' ? 'bg-slate-100 text-slate-900' : 'hover:bg-slate-50'
          }`}
        >
          <div className="h-8 w-8 rounded-full bg-slate-100 border border-slate-200 flex items-center justify-center text-xs font-semibold text-slate-700 overflow-hidden shrink-0">
            {user.photoUrl ? (
              <img src={user.photoUrl} alt={user.displayName} className="w-full h-full object-cover" />
            ) : (
              user.displayName?.charAt(0)?.toUpperCase() || 'A'
            )}
          </div>
          <div className="min-w-0">
            <p className="text-xs font-medium text-slate-900 truncate">{user.displayName}</p>
            <p className="text-[11px] text-slate-500 truncate">{user.email}</p>
          </div>
        </button>
        <button
          type="button"
          onClick={handleLogout}
          className="w-full h-9 px-2.5 rounded-lg flex items-center gap-2.5 text-sm text-slate-600 hover:bg-rose-50 hover:text-rose-600 transition-colors cursor-pointer"
        >
          <LogOut className="w-4 h-4" />
          <span>Keluar</span>
        </button>
      </div>
    </div>
  );

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-[#F8F9FB]">
        <div className="flex flex-col items-center gap-3">
          <div className="h-7 w-7 rounded-full border-2 border-slate-200 border-t-blue-600 animate-spin" />
          <p className="text-xs font-medium text-slate-500">Memuat data admin...</p>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-[#F8F9FB] text-slate-900 flex overflow-x-clip">
      {/* Desktop sidebar */}
      <aside className="hidden lg:block fixed inset-y-0 left-0 z-30">
        {sidebarContent}
      </aside>

      {/* Mobile slide-over sidebar */}
      {sidebarOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div className="fixed inset-0 bg-slate-900/40" onClick={() => setSidebarOpen(false)} />
          <div className="relative z-10 h-full">{sidebarContent}</div>
        </div>
      )}

      {/* Main area */}
      <div className="flex-1 flex flex-col min-w-0 lg:pl-60">
        {/* Top bar */}
        <header className="sticky top-0 z-20 h-14 bg-white border-b border-slate-200 px-4 sm:px-6 flex items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setSidebarOpen(true)}
              className="lg:hidden h-8 w-8 rounded-lg border border-slate-200 flex items-center justify-center text-slate-600 hover:bg-slate-50"
              aria-label="Buka menu"
            >
              <Menu className="w-4 h-4" />
            </button>
            <div className="min-w-0">
              <h1 className="text-sm sm:text-base font-semibold text-slate-900 truncate">
                {sectionMeta[section].title}
              </h1>
            </div>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            {section === 'rooms' && (
              <GlassButton
                size="sm"
                material="tinted"
                className="bg-blue-600 text-white"
                icon={<Plus />}
                iconPosition="start"
                onClick={() => { setRoomFormData({ name: '' }); setModalMode('create-room'); }}
              >
                Tambah kamar
              </GlassButton>
            )}
            {section === 'users' && (
              <GlassButton
                size="sm"
                material="tinted"
                className="bg-blue-600 text-white"
                icon={<Plus />}
                iconPosition="start"
                onClick={() => {
                  setUserFormData({
                    displayName: '', email: '', password: '', phoneNumber: '',
                    bypassQuota: 3, maxBypassQuota: 3, skipCredits: 0, bypassDebt: 0,
                    turnOrder: 0, role: 'student', roomId: '', status: 'aktif'
                  });
                  setModalMode('create-user');
                }}
              >
                Tambah pengguna
              </GlassButton>
            )}
            {section === 'purchases' && (
              <GlassButton size="sm" icon={<Download />} iconPosition="start" onClick={handleExportCSV}>
                Export CSV
              </GlassButton>
            )}
          </div>
        </header>

        <main className="flex-1 px-4 sm:px-6 py-6 max-w-[1440px] w-full mx-auto space-y-6">
          <p className="text-xs text-slate-500 -mt-2">{sectionMeta[section].subtitle}</p>

          {/* ================= RINGKASAN ================= */}
          {section === 'overview' && (
            <div className="space-y-6">
              {/* 4 clean stat cards */}
              <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
                <div className="bg-white border border-slate-200 rounded-xl p-5">
                  <p className="text-xs font-medium text-slate-500">Total pengguna</p>
                  <p className="text-2xl font-semibold text-slate-900 mt-1.5 tabular-nums">{analytics.totalUsers}</p>
                  <p className="text-xs text-slate-500 mt-1 tabular-nums">{analytics.activeStudents} aktif, {analytics.cutiStudents} cuti</p>
                </div>
                <div className="bg-white border border-slate-200 rounded-xl p-5">
                  <p className="text-xs font-medium text-slate-500">Kamar terdaftar</p>
                  <p className="text-2xl font-semibold text-slate-900 mt-1.5 tabular-nums">{analytics.totalRooms}</p>
                  <p className={`text-xs mt-1 tabular-nums ${analytics.emptyRooms > 0 ? 'text-rose-600 font-medium' : 'text-slate-500'}`}>
                    {analytics.emptyRooms > 0 ? `${analytics.emptyRooms} kamar air habis` : 'Semua air tersedia'}
                  </p>
                </div>
                <div className="bg-white border border-slate-200 rounded-xl p-5">
                  <p className="text-xs font-medium text-slate-500">Pengeluaran bulan ini</p>
                  <p className="text-2xl font-semibold text-slate-900 mt-1.5 tabular-nums">
                    Rp {analytics.monthSpend.toLocaleString()}
                  </p>
                  <p className="text-xs text-slate-500 mt-1 tabular-nums">{analytics.monthGallons} galon dari {analytics.totalGallons} total</p>
                </div>
                <div className="bg-white border border-slate-200 rounded-xl p-5">
                  <p className="text-xs font-medium text-slate-500">Pesanan kurir aktif</p>
                  <p className="text-2xl font-semibold text-slate-900 mt-1.5 tabular-nums">{analytics.activeDeliveries}</p>
                  <p className="text-xs text-slate-500 mt-1 tabular-nums">{analytics.onlineCouriers}/{analytics.couriersCount} kurir online</p>
                </div>
              </div>

              {/* Chart + Top Pembeli */}
              <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
                <div className="lg:col-span-8 bg-white border border-slate-200 rounded-xl p-5">
                  <div className="flex items-center justify-between mb-6">
                    <div>
                      <h2 className="text-sm font-semibold text-slate-900">Pengeluaran 6 bulan terakhir</h2>
                      <p className="text-xs text-slate-500 mt-0.5 tabular-nums">Total sepanjang waktu: Rp {analytics.totalSpend.toLocaleString()}</p>
                    </div>
                  </div>
                  <div className="grid grid-cols-6 gap-3 h-48 items-end border-b border-slate-100 pb-3">
                    {analytics.monthlySeries.map((m, idx) => {
                      const pct = m.spend > 0 ? Math.max(6, Math.round((m.spend / analytics.maxMonthSpend) * 100)) : 2;
                      const isCurrent = idx === analytics.monthlySeries.length - 1;
                      return (
                        <div key={m.key} className="flex flex-col items-center justify-end h-full gap-2">
                          <span className="text-[11px] text-slate-500 tabular-nums">
                            {m.spend > 0 ? `${Math.round(m.spend / 1000)}k` : '0'}
                          </span>
                          <div
                            className={`w-full max-w-[44px] rounded-t-md transition-all ${
                              isCurrent ? 'bg-blue-600' : 'bg-slate-200 hover:bg-slate-300'
                            }`}
                            style={{ height: `${pct}%` }}
                            title={`${m.label}: Rp ${m.spend.toLocaleString()} (${m.count} galon)`}
                          />
                          <span className={`text-xs ${isCurrent ? 'font-medium text-slate-900' : 'text-slate-500'}`}>
                            {m.label}
                          </span>
                        </div>
                      );
                    })}
                  </div>
                </div>

                <div className="lg:col-span-4 bg-white border border-slate-200 rounded-xl p-5">
                  <h2 className="text-sm font-semibold text-slate-900 mb-4">Pembeli terbanyak</h2>
                  {analytics.topBuyers.length === 0 ? (
                    <p className="text-xs text-slate-400 py-6 text-center">Belum ada transaksi</p>
                  ) : (
                    <div className="divide-y divide-slate-100">
                      {analytics.topBuyers.map((b, i) => (
                        <div key={b.name + i} className="py-2.5 flex items-center justify-between gap-3">
                          <div className="flex items-center gap-2.5 min-w-0">
                            <span className="text-xs text-slate-400 tabular-nums w-4">{i + 1}</span>
                            <span className="text-sm text-slate-800 truncate">{b.name}</span>
                          </div>
                          <span className="text-xs font-medium text-slate-600 tabular-nums shrink-0">{b.count}x</span>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>

              {/* Status Kamar Data Table */}
              <div className="bg-white border border-slate-200 rounded-xl overflow-hidden">
                <div className="px-5 py-4 border-b border-slate-100 flex items-center justify-between">
                  <h2 className="text-sm font-semibold text-slate-900">Status kamar</h2>
                  <button
                    type="button"
                    onClick={() => selectNav('rooms')}
                    className="text-xs font-medium text-blue-600 hover:text-blue-700 cursor-pointer"
                  >
                    Kelola semua
                  </button>
                </div>
                <div className="overflow-x-auto custom-scrollbar">
                  <table className="w-full text-left border-collapse min-w-[640px]">
                    <thead>
                      <tr className="bg-slate-50 border-b border-slate-200 text-xs font-medium text-slate-500">
                        <th className="py-2.5 px-4">Kamar</th>
                        <th className="py-2.5 px-4">Penghuni</th>
                        <th className="py-2.5 px-4">Giliran aktif</th>
                        <th className="py-2.5 px-4">Status air</th>
                        <th className="py-2.5 px-4">Siklus</th>
                        <th className="py-2.5 px-4 text-right">Aksi</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100 text-sm">
                      {rooms.length === 0 ? (
                        <tr>
                          <td colSpan={6} className="py-10 text-center text-xs text-slate-400">Belum ada kamar terdaftar</td>
                        </tr>
                      ) : (
                        rooms.map(r => {
                          const active = getActiveMember(r);
                          const isEmpty = r.waterStatus === 'empty';
                          return (
                            <tr key={r.id} className="hover:bg-slate-50 transition-colors">
                              <td className="py-3 px-4 font-medium text-slate-900">{r.name}</td>
                              <td className="py-3 px-4 text-slate-600 tabular-nums">{(r.memberUids || []).length} orang</td>
                              <td className="py-3 px-4 text-slate-700">{active?.displayName || '-'}</td>
                              <td className="py-3 px-4">
                                {isEmpty ? <StatusDot color="rose" label="Habis" /> : <StatusDot color="emerald" label="Tersedia" />}
                              </td>
                              <td className="py-3 px-4 text-slate-600 tabular-nums">#{r.cycleCount || 0}</td>
                              <td className="py-3 px-4 text-right">
                                <div className="inline-flex items-center gap-2">
                                  {isEmpty && (
                                    <button
                                      type="button"
                                      onClick={() => handleMarkWaterAvailable(r)}
                                      className="px-2.5 py-1 rounded-md border border-emerald-200 bg-emerald-50 text-emerald-700 hover:bg-emerald-100 text-xs font-medium cursor-pointer"
                                    >
                                      Air ada
                                    </button>
                                  )}
                                  <button
                                    type="button"
                                    disabled={actionLoading || !active}
                                    onClick={() => forceAdvanceTurn(r)}
                                    className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md border border-slate-200 bg-white text-slate-700 hover:bg-slate-50 text-xs font-medium disabled:opacity-40 cursor-pointer"
                                  >
                                    <FastForward className="w-3 h-3" />
                                    Majukan
                                  </button>
                                </div>
                              </td>
                            </tr>
                          );
                        })
                      )}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          )}

          {/* ================= KAMAR ================= */}
          {section === 'rooms' && (
            <div className="bg-white border border-slate-200 rounded-xl overflow-clip">
              <div className="p-4 border-b border-slate-100 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <GlassInput
                  size="lg"
                  start={<Search className="w-4 h-4" />}
                  placeholder="Cari nama kamar..."
                  value={searchQuery}
                  onValueChange={(next) => setSearchQuery(next)}
                  clearable
                  clearLabel="Hapus pencarian"
                  className="w-full max-w-sm"
                />
                <span className="text-xs text-slate-500 tabular-nums">{filteredRooms.length} kamar</span>
              </div>

              <div className="overflow-x-auto custom-scrollbar">
                <table className="w-full text-left border-collapse min-w-[720px]">
                  <thead>
                    <tr className="bg-slate-50 border-b border-slate-200 text-xs font-medium text-slate-500">
                      <th className="py-2.5 px-4">
                        <SortButton label="Kamar" active={roomSort.key === 'name'} dir={roomSort.dir} onClick={() => toggleSort(roomSort, 'name', setRoomSort)} />
                      </th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Penghuni" active={roomSort.key === 'members'} dir={roomSort.dir} onClick={() => toggleSort(roomSort, 'members', setRoomSort)} />
                      </th>
                      <th className="py-2.5 px-4">Giliran aktif</th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Status air" active={roomSort.key === 'waterStatus'} dir={roomSort.dir} onClick={() => toggleSort(roomSort, 'waterStatus', setRoomSort)} />
                      </th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Siklus" active={roomSort.key === 'cycleCount'} dir={roomSort.dir} onClick={() => toggleSort(roomSort, 'cycleCount', setRoomSort)} />
                      </th>
                      <th className="py-2.5 px-4 text-right">Aksi</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 text-sm">
                    {paginatedRooms.length === 0 ? (
                      <tr><td colSpan={6} className="py-10 text-center text-xs text-slate-400">Tidak ada kamar ditemukan</td></tr>
                    ) : (
                      paginatedRooms.map(r => {
                        const active = getActiveMember(r);
                        const isEmpty = r.waterStatus === 'empty';
                        return (
                          <tr key={r.id} className="hover:bg-slate-50 transition-colors">
                            <td className="py-3 px-4 font-medium text-slate-900">{r.name}</td>
                            <td className="py-3 px-4 text-slate-600 tabular-nums">{(r.memberUids || []).length} orang</td>
                            <td className="py-3 px-4 text-slate-700">{active?.displayName || '-'}</td>
                            <td className="py-3 px-4">
                              {isEmpty ? <StatusDot color="rose" label="Habis" /> : <StatusDot color="emerald" label="Tersedia" />}
                            </td>
                            <td className="py-3 px-4 text-slate-600 tabular-nums">#{r.cycleCount || 0}</td>
                            <td className="py-3 px-4 text-right">
                              <div className="inline-flex items-center gap-1.5">
                                <button
                                  type="button"
                                  onClick={() => openRoomAction(r, 'room-detail')}
                                  className="px-2.5 py-1 rounded-md border border-slate-200 bg-white hover:bg-slate-50 text-xs font-medium text-slate-700 cursor-pointer"
                                >
                                  Detail
                                </button>
                                <button
                                  type="button"
                                  onClick={() => openRoomAction(r, 'edit-room')}
                                  className="px-2.5 py-1 rounded-md border border-slate-200 bg-white hover:bg-slate-50 text-xs font-medium text-slate-700 cursor-pointer"
                                >
                                  Atur urutan
                                </button>
                                <button
                                  type="button"
                                  aria-label="Hapus kamar"
                                  onClick={() => openRoomAction(r, 'delete-room')}
                                  className="h-7 w-7 rounded-md border border-slate-200 bg-white hover:bg-rose-50 hover:border-rose-200 hover:text-rose-600 text-slate-500 flex items-center justify-center cursor-pointer"
                                >
                                  <Trash2 className="w-3.5 h-3.5" />
                                </button>
                              </div>
                            </td>
                          </tr>
                        );
                      })
                    )}
                  </tbody>
                </table>
              </div>
              <PaginationBar current={roomsPage} total={totalRoomPages} totalItems={filteredRooms.length} onChange={setRoomsPage} />
            </div>
          )}

          {/* ================= PENGGUNA ================= */}
          {section === 'users' && (
            <div className="bg-white border border-slate-200 rounded-xl overflow-clip">
              <div className="p-4 border-b border-slate-100 flex flex-col md:flex-row md:items-center gap-3">
                <GlassInput
                  size="lg"
                  start={<Search className="w-4 h-4" />}
                  placeholder="Cari nama atau email..."
                  value={searchQuery}
                  onValueChange={(next) => setSearchQuery(next)}
                  clearable
                  clearLabel="Hapus pencarian"
                  className="w-full max-w-sm"
                />
                <div className="flex flex-wrap items-center gap-2">
                  <AnimatedSelect
                    label="Filter role"
                    value={roleFilter}
                    onChange={(val) => setRoleFilter((val || 'all') as 'all' | UserRole)}
                    options={[
                      { value: 'all', label: 'Semua role' },
                      { value: 'student', label: 'Penghuni' },
                      { value: 'tukang_galon', label: 'Kurir' },
                      { value: 'admin', label: 'Admin' }
                    ]}
                    className="w-full sm:w-44"
                  />
                  <AnimatedSelect
                    label="Filter status"
                    value={statusFilter}
                    onChange={(val) => setStatusFilter((val || 'all') as 'all' | 'aktif' | 'cuti')}
                    options={[
                      { value: 'all', label: 'Semua status' },
                      { value: 'aktif', label: 'Aktif' },
                      { value: 'cuti', label: 'Cuti' }
                    ]}
                    className="w-full sm:w-44"
                  />
                </div>
              </div>

              <div className="overflow-x-auto custom-scrollbar">
                <table className="w-full text-left border-collapse min-w-[860px]">
                  <thead>
                    <tr className="bg-slate-50 border-b border-slate-200 text-xs font-medium text-slate-500">
                      <th className="py-2.5 px-4">
                        <SortButton label="Pengguna" active={userSort.key === 'displayName'} dir={userSort.dir} onClick={() => toggleSort(userSort, 'displayName', setUserSort)} />
                      </th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Role" active={userSort.key === 'role'} dir={userSort.dir} onClick={() => toggleSort(userSort, 'role', setUserSort)} />
                      </th>
                      <th className="py-2.5 px-4">Kamar</th>
                      <th className="py-2.5 px-4">Status</th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Urutan" active={userSort.key === 'turnOrder'} dir={userSort.dir} onClick={() => toggleSort(userSort, 'turnOrder', setUserSort)} />
                      </th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Bypass" active={userSort.key === 'bypassQuota'} dir={userSort.dir} onClick={() => toggleSort(userSort, 'bypassQuota', setUserSort)} />
                      </th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Utang" active={userSort.key === 'bypassDebt'} dir={userSort.dir} onClick={() => toggleSort(userSort, 'bypassDebt', setUserSort)} />
                      </th>
                      <th className="py-2.5 px-4 text-right">Aksi</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 text-sm">
                    {paginatedUsers.length === 0 ? (
                      <tr><td colSpan={8} className="py-10 text-center text-xs text-slate-400">Tidak ada pengguna ditemukan</td></tr>
                    ) : (
                      paginatedUsers.map(u => (
                        <tr key={u.uid} className="hover:bg-slate-50 transition-colors">
                          <td className="py-3 px-4">
                            <div className="flex items-center gap-2.5">
                              <div className="h-8 w-8 rounded-full bg-slate-100 border border-slate-200 flex items-center justify-center text-xs font-semibold text-slate-600 overflow-hidden shrink-0">
                                {u.photoUrl ? <img src={u.photoUrl} alt={u.displayName} className="w-full h-full object-cover" /> : u.displayName.charAt(0)}
                              </div>
                              <div className="min-w-0">
                                <p className="font-medium text-slate-900 truncate">{u.displayName}</p>
                                <p className="text-xs text-slate-500 truncate">{u.email}</p>
                              </div>
                            </div>
                          </td>
                          <td className="py-3 px-4 text-xs text-slate-700 capitalize">{u.role.replace('_', ' ')}</td>
                          <td className="py-3 px-4 text-slate-600">{rooms.find(r => r.id === u.roomId)?.name || '-'}</td>
                          <td className="py-3 px-4">
                            {u.status === 'cuti' ? <StatusDot color="amber" label="Cuti" /> : <StatusDot color="emerald" label="Aktif" />}
                          </td>
                          <td className="py-3 px-4 text-slate-600 tabular-nums">#{u.turnOrder || 0}</td>
                          <td className="py-3 px-4 text-slate-600 tabular-nums">{u.bypassQuota ?? 0}/{u.maxBypassQuota ?? 3}</td>
                          <td className="py-3 px-4 tabular-nums">
                            <span className={(u.bypassDebt || 0) > 0 ? 'text-rose-600 font-medium' : 'text-slate-400'}>
                              {u.bypassDebt || 0}
                            </span>
                          </td>
                          <td className="py-3 px-4 text-right">
                            <div className="inline-flex items-center gap-1.5">
                              <button
                                type="button"
                                onClick={() => handleQuickToggleStatus(u)}
                                className="px-2 py-1 rounded-md border border-slate-200 bg-white hover:bg-slate-50 text-xs font-medium text-slate-700 cursor-pointer"
                              >
                                {u.status === 'cuti' ? 'Aktifkan' : 'Cuti'}
                              </button>
                              {(u.bypassDebt || 0) > 0 && (
                                <button
                                  type="button"
                                  onClick={() => handleQuickSettleDebt(u)}
                                  className="px-2 py-1 rounded-md border border-emerald-200 bg-emerald-50 hover:bg-emerald-100 text-xs font-medium text-emerald-700 cursor-pointer"
                                >
                                  -1
                                </button>
                              )}
                              <button
                                type="button"
                                aria-label="Detail pengguna"
                                onClick={() => openUserAction(u, 'user-detail')}
                                className="h-7 w-7 rounded-md border border-slate-200 bg-white hover:bg-slate-50 text-slate-600 flex items-center justify-center cursor-pointer"
                              >
                                <Eye className="w-3.5 h-3.5" />
                              </button>
                              <button
                                type="button"
                                aria-label="Edit pengguna"
                                onClick={() => openUserAction(u, 'edit')}
                                className="h-7 w-7 rounded-md border border-slate-200 bg-white hover:bg-slate-50 text-slate-600 flex items-center justify-center cursor-pointer"
                              >
                                <Pencil className="w-3.5 h-3.5" />
                              </button>
                              <button
                                type="button"
                                aria-label="Hapus pengguna"
                                onClick={() => openUserAction(u, 'delete')}
                                className="h-7 w-7 rounded-md border border-slate-200 bg-white hover:bg-rose-50 hover:border-rose-200 hover:text-rose-600 text-slate-500 flex items-center justify-center cursor-pointer"
                              >
                                <Trash2 className="w-3.5 h-3.5" />
                              </button>
                            </div>
                          </td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
              <PaginationBar current={usersPage} total={totalUserPages} totalItems={filteredUsers.length} onChange={setUsersPage} />
            </div>
          )}

          {/* ================= PESANAN KURIR ================= */}
          {section === 'deliveries' && (
            <div className="bg-white border border-slate-200 rounded-xl overflow-clip">
              <div className="p-4 border-b border-slate-100 flex flex-col md:flex-row md:items-center gap-3">
                <GlassInput
                  size="lg"
                  start={<Search className="w-4 h-4" />}
                  placeholder="Cari kamar, pemesan, atau kurir..."
                  value={searchQuery}
                  onValueChange={(next) => setSearchQuery(next)}
                  clearable
                  clearLabel="Hapus pencarian"
                  className="w-full max-w-sm"
                />
                <div className="flex flex-wrap items-center gap-2">
                  <AnimatedSelect
                    label="Filter kamar"
                    value={roomFilter}
                    onChange={(val) => setRoomFilter(val || 'all')}
                    options={[{ value: 'all', label: 'Semua kamar' }, ...rooms.map(r => ({ value: r.id, label: r.name }))]}
                    search="Cari kamar..."
                    empty="Kamar tidak ditemukan"
                    className="w-full sm:w-48"
                  />
                  <AnimatedSelect
                    label="Filter status pesanan"
                    value={orderStatusFilter}
                    onChange={(val) => setOrderStatusFilter((val || 'all') as typeof orderStatusFilter)}
                    options={[
                      { value: 'all', label: 'Semua status' },
                      { value: 'pending', label: 'Menunggu' },
                      { value: 'processing', label: 'Diantar' },
                      { value: 'delivered', label: 'Sampai' },
                      { value: 'completed', label: 'Selesai' },
                      { value: 'cancelled', label: 'Batal' }
                    ]}
                    className="w-full sm:w-44"
                  />
                </div>
              </div>

              <div className="overflow-x-auto custom-scrollbar">
                <table className="w-full text-left border-collapse min-w-[820px]">
                  <thead>
                    <tr className="bg-slate-50 border-b border-slate-200 text-xs font-medium text-slate-500">
                      <th className="py-2.5 px-4">
                        <SortButton label="Waktu" active={deliverySort.key === 'timestamp'} dir={deliverySort.dir} onClick={() => toggleSort(deliverySort, 'timestamp', setDeliverySort)} />
                      </th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Kamar" active={deliverySort.key === 'roomName'} dir={deliverySort.dir} onClick={() => toggleSort(deliverySort, 'roomName', setDeliverySort)} />
                      </th>
                      <th className="py-2.5 px-4">Pemesan</th>
                      <th className="py-2.5 px-4">Kurir</th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Biaya" active={deliverySort.key === 'cost'} dir={deliverySort.dir} onClick={() => toggleSort(deliverySort, 'cost', setDeliverySort)} />
                      </th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Status" active={deliverySort.key === 'status'} dir={deliverySort.dir} onClick={() => toggleSort(deliverySort, 'status', setDeliverySort)} />
                      </th>
                      <th className="py-2.5 px-4">Bukti</th>
                      <th className="py-2.5 px-4 text-right">Aksi</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 text-sm">
                    {paginatedDeliveries.length === 0 ? (
                      <tr><td colSpan={8} className="py-10 text-center text-xs text-slate-400">Tidak ada pesanan kurir</td></tr>
                    ) : (
                      paginatedDeliveries.map(o => (
                        <tr key={o.id} className="hover:bg-slate-50 transition-colors">
                          <td className="py-3 px-4 text-xs text-slate-500 whitespace-nowrap tabular-nums">{formatDate(o.timestamp)}</td>
                          <td className="py-3 px-4 font-medium text-slate-900">{o.roomName}</td>
                          <td className="py-3 px-4 text-slate-700">{o.buyerName}</td>
                          <td className="py-3 px-4 text-slate-600">{o.tukangGalonName || 'Siapa saja'}</td>
                          <td className="py-3 px-4 text-slate-900 font-medium tabular-nums whitespace-nowrap">Rp {(o.cost || 0).toLocaleString()}</td>
                          <td className="py-3 px-4">{deliveryDot(o.status)}</td>
                          <td className="py-3 px-4">
                            <div className="inline-flex items-center gap-1.5">
                              {o.photoUrls && o.photoUrls.length > 0 && (
                                <button type="button" onClick={() => openProofPreview(o.photoUrls)} className="px-2 py-0.5 rounded border border-slate-200 text-xs text-slate-600 hover:bg-slate-50 cursor-pointer">
                                  Beli
                                </button>
                              )}
                              {o.deliveryProofUrls && o.deliveryProofUrls.length > 0 && (
                                <button type="button" onClick={() => openProofPreview(o.deliveryProofUrls)} className="px-2 py-0.5 rounded border border-emerald-200 bg-emerald-50 text-xs text-emerald-700 hover:bg-emerald-100 cursor-pointer">
                                  Kurir
                                </button>
                              )}
                            </div>
                          </td>
                          <td className="py-3 px-4 text-right">
                            {['pending', 'processing', 'delivered'].includes(o.status) && (
                              <div className="inline-flex items-center gap-1.5">
                                <button type="button" onClick={() => handleAdminForceCompleteOrder(o)} className="px-2.5 py-1 rounded-md border border-emerald-200 bg-emerald-50 hover:bg-emerald-100 text-xs font-medium text-emerald-700 cursor-pointer">
                                  Selesaikan
                                </button>
                                <button type="button" onClick={() => handleAdminCancelOrder(o)} className="px-2.5 py-1 rounded-md border border-rose-200 bg-rose-50 hover:bg-rose-100 text-xs font-medium text-rose-700 cursor-pointer">
                                  Batal
                                </button>
                              </div>
                            )}
                          </td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
              <PaginationBar current={ordersPage} total={totalOrderPages} totalItems={filteredDeliveries.length} onChange={setOrdersPage} />
            </div>
          )}

          {/* ================= RIWAYAT PEMBELIAN ================= */}
          {section === 'purchases' && (
            <div className="bg-white border border-slate-200 rounded-xl overflow-clip">
              <div className="p-4 border-b border-slate-100 flex flex-col md:flex-row md:items-center gap-3">
                <GlassInput
                  size="lg"
                  start={<Search className="w-4 h-4" />}
                  placeholder="Cari kamar, pembeli, atau catatan..."
                  value={searchQuery}
                  onValueChange={(next) => setSearchQuery(next)}
                  clearable
                  clearLabel="Hapus pencarian"
                  className="w-full max-w-sm"
                />
                <AnimatedSelect
                  label="Filter kamar"
                  value={roomFilter}
                  onChange={(val) => setRoomFilter(val || 'all')}
                  options={[{ value: 'all', label: 'Semua kamar' }, ...rooms.map(r => ({ value: r.id, label: r.name }))]}
                  search="Cari kamar..."
                  empty="Kamar tidak ditemukan"
                  className="w-full sm:w-48"
                />
              </div>

              <div className="overflow-x-auto custom-scrollbar">
                <table className="w-full text-left border-collapse">
                  <thead>
                    <tr className="bg-slate-50 border-b border-slate-200 text-xs font-medium text-slate-500">
                      <th className="py-2.5 px-4">
                        <SortButton label="Waktu" active={purchaseSort.key === 'timestamp'} dir={purchaseSort.dir} onClick={() => toggleSort(purchaseSort, 'timestamp', setPurchaseSort)} />
                      </th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Kamar" active={purchaseSort.key === 'roomName'} dir={purchaseSort.dir} onClick={() => toggleSort(purchaseSort, 'roomName', setPurchaseSort)} />
                      </th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Pembeli" active={purchaseSort.key === 'buyerName'} dir={purchaseSort.dir} onClick={() => toggleSort(purchaseSort, 'buyerName', setPurchaseSort)} />
                      </th>
                      <th className="py-2.5 px-4">Sumber & jenis</th>
                      <th className="py-2.5 px-4">
                        <SortButton label="Biaya" active={purchaseSort.key === 'cost'} dir={purchaseSort.dir} onClick={() => toggleSort(purchaseSort, 'cost', setPurchaseSort)} />
                      </th>
                      <th className="py-2.5 px-4">Bukti</th>
                      <th className="py-2.5 px-4 text-right">Aksi</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 text-sm">
                    {paginatedPurchases.length === 0 ? (
                      <tr><td colSpan={7} className="py-10 text-center text-xs text-slate-400">Tidak ada riwayat pembelian</td></tr>
                    ) : (
                      paginatedPurchases.map(p => (
                        <tr key={p.id} className="hover:bg-slate-50 transition-colors">
                          <td className="py-3 px-4 text-xs text-slate-500 whitespace-nowrap tabular-nums">{formatDate(p.timestamp)}</td>
                          <td className="py-3 px-4 font-medium text-slate-900">{p.roomName}</td>
                          <td className="py-3 px-4">
                            <span className="text-slate-800">{p.buyerName}</span>
                            {p.isDebtPayment && (
                              <span className="ml-2 text-[11px] font-medium text-rose-600">Pelunasan</span>
                            )}
                          </td>
                          <td className="py-3 px-4 text-xs text-slate-600">
                            <div>{p.paymentMethod === 'kas' ? 'Kas kamar' : 'Pribadi'} &middot; {p.gallonType || 'isi_ulang'}</div>
                            {p.description && <div className="text-[11px] text-slate-400 mt-0.5 max-w-[200px] truncate">{p.description}</div>}
                          </td>
                          <td className="py-3 px-4 font-medium text-slate-900 tabular-nums whitespace-nowrap">
                            Rp {(p.cost || 0).toLocaleString()}
                          </td>
                          <td className="py-3 px-4">
                            {(p.photoUrls && p.photoUrls.length > 0) || (p.deliveryProofUrls && p.deliveryProofUrls.length > 0) ? (
                              <div className="inline-flex items-center gap-1.5">
                                {p.photoUrls && p.photoUrls.length > 0 && (
                                  <button
                                    type="button"
                                    onClick={() => openProofPreview(p.photoUrls)}
                                    className="inline-flex items-center gap-1 px-2 py-1 rounded-md border border-slate-200 bg-white hover:bg-slate-50 text-xs font-medium text-slate-700 cursor-pointer whitespace-nowrap"
                                  >
                                    <ImageIcon className="w-3.5 h-3.5 text-slate-500" />
                                    <span>Bukti{p.photoUrls.length > 1 ? ` (${p.photoUrls.length})` : ''}</span>
                                  </button>
                                )}
                                {p.deliveryProofUrls && p.deliveryProofUrls.length > 0 && (
                                  <button
                                    type="button"
                                    onClick={() => openProofPreview(p.deliveryProofUrls)}
                                    className="inline-flex items-center gap-1 px-2 py-1 rounded-md border border-emerald-200 bg-emerald-50 hover:bg-emerald-100 text-xs font-medium text-emerald-700 cursor-pointer whitespace-nowrap"
                                  >
                                    <span>Kurir</span>
                                  </button>
                                )}
                              </div>
                            ) : (
                              <span className="text-xs text-slate-400">-</span>
                            )}
                          </td>
                          <td className="py-3 px-4 text-right">
                            <button
                              type="button"
                              aria-label="Hapus transaksi"
                              onClick={() => handleDeletePurchase(p)}
                              className="inline-flex h-7 w-7 rounded-md border border-slate-200 bg-white hover:bg-rose-50 hover:border-rose-200 hover:text-rose-600 text-slate-500 items-center justify-center cursor-pointer"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          </td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
              <PaginationBar current={purchasesPage} total={totalPurchasePages} totalItems={filteredPurchases.length} onChange={setPurchasesPage} />
            </div>
          )}

          {/* ================= PENGATURAN ================= */}
          {section === 'settings' && (
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 max-w-4xl">
              <div className="bg-white border border-slate-200 rounded-xl p-6 space-y-5">
                <div>
                  <h2 className="text-sm font-semibold text-slate-900">Logo aplikasi</h2>
                  <p className="text-xs text-slate-500 mt-0.5">Tampil pada sidebar, header, dan halaman login</p>
                </div>
                <div className="flex items-center gap-5">
                  <div className="h-24 w-24 rounded-xl border border-dashed border-slate-300 bg-slate-50 flex items-center justify-center overflow-hidden relative shrink-0">
                    {settings?.logoUrl ? (
                      <img src={settings.logoUrl} alt="Logo" className="w-full h-full object-contain p-2" />
                    ) : (
                      <Droplets className="w-7 h-7 text-slate-400" />
                    )}
                    {uploadingLogo && (
                      <div className="absolute inset-0 bg-white/80 flex items-center justify-center">
                        <div className="w-5 h-5 border-2 border-slate-200 border-t-blue-600 rounded-full animate-spin" />
                      </div>
                    )}
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <label className="cursor-pointer">
                      <input type="file" className="hidden" accept="image/png,image/jpeg" onChange={handleLogoUpload} disabled={uploadingLogo} />
                      <span className="inline-flex h-9 items-center justify-center rounded-lg bg-blue-600 hover:bg-blue-700 px-4 text-xs font-medium text-white transition-colors">
                        Upload logo
                      </span>
                    </label>
                    {settings?.logoUrl && (
                      <button
                        type="button"
                        onClick={handleResetLogo}
                        className="h-9 px-4 rounded-lg border border-slate-200 text-xs font-medium text-slate-600 hover:bg-slate-50 cursor-pointer"
                      >
                        Reset
                      </button>
                    )}
                  </div>
                </div>
              </div>

              <div className="space-y-4">
                <div className="bg-white border border-slate-200 rounded-xl p-6 flex items-center justify-between gap-4">
                  <div>
                    <h2 className="text-sm font-semibold text-slate-900">Notifikasi WhatsApp</h2>
                    <p className="text-xs text-slate-500 mt-0.5">Kirim pesan otomatis saat ganti giliran dan pesanan baru</p>
                  </div>
                  <Switch
                    checked={!!settings?.isWANotificationsEnabled}
                    onChange={toggleWANotifications}
                    label={settings?.isWANotificationsEnabled ? 'Aktif' : 'Mati'}
                    disabled={actionLoading}
                    size="sm"
                  />
                </div>

                <div className="bg-white border border-slate-200 rounded-xl p-6 space-y-4">
                  <div>
                    <h2 className="text-sm font-semibold text-slate-900">Pemeliharaan massal</h2>
                    <p className="text-xs text-slate-500 mt-0.5">Terapkan perubahan ke seluruh siswa atau kamar sekaligus</p>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <GlassActionButton
                      size="md"
                      material="tinted"
                      className="bg-blue-600 text-white"
                      pendingLabel="Mereset..."
                      successLabel="Selesai"
                      onAction={handleBulkResetBypassQuota}
                    >
                      Reset kuota bypass
                    </GlassActionButton>
                    <GlassActionButton
                      size="md"
                      material="tinted"
                      className="bg-emerald-600 text-white"
                      pendingLabel="Mereset..."
                      successLabel="Selesai"
                      onAction={handleBulkResetWaterStatus}
                    >
                      Reset status air
                    </GlassActionButton>
                  </div>
                </div>
              </div>
            </div>
          )}

          {/* ================= PROFIL AKUN ================= */}
          {section === 'profile' && (
            <Profile user={user} onUpdate={(updated) => onUpdateUser?.(updated)} embedded />
          )}
        </main>
      </div>

      {/* ================= MODALS ================= */}
      <Modal isOpen={modalMode === 'room-detail'} onClose={() => setModalMode(null)} title={`Detail kamar: ${selectedRoom?.name}`} maxWidth="max-w-3xl">
        {selectedRoom && (
          <div className="space-y-5">
            {getActiveMember(selectedRoom) && (
              <div className="rounded-xl border border-blue-200 bg-blue-50 px-4 py-3 flex items-center justify-between">
                <div>
                  <p className="text-xs text-blue-700 font-medium">Penanggung jawab aktif</p>
                  <p className="text-base font-semibold text-slate-900">{getActiveMember(selectedRoom)?.displayName}</p>
                </div>
                <StatusDot color="blue" label="Sedang giliran" />
              </div>
            )}

            <div className="flex gap-1 border-b border-slate-200">
              {(['members', 'history'] as const).map(tab => (
                <button
                  key={tab}
                  type="button"
                  onClick={() => setRoomModalTab(tab)}
                  className={`px-4 py-2 text-sm font-medium border-b-2 transition-colors cursor-pointer ${
                    roomModalTab === tab ? 'border-blue-600 text-blue-600' : 'border-transparent text-slate-500 hover:text-slate-900'
                  }`}
                >
                  {tab === 'members' ? 'Penghuni' : 'Transaksi'}
                </button>
              ))}
            </div>

            {roomModalTab === 'members' ? (
              <div className="border border-slate-200 rounded-xl overflow-hidden">
                <table className="w-full text-left border-collapse text-sm">
                  <thead>
                    <tr className="bg-slate-50 border-b border-slate-200 text-xs font-medium text-slate-500">
                      <th className="py-2 px-4">Nama</th>
                      <th className="py-2 px-4">Urutan</th>
                      <th className="py-2 px-4">Bypass</th>
                      <th className="py-2 px-4 text-right">Pembelian</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {sortRoomMembers(users.filter(u => u.roomId === selectedRoom.id)).map(m => (
                      <tr key={m.uid}>
                        <td className="py-2.5 px-4 font-medium text-slate-900">{m.displayName}</td>
                        <td className="py-2.5 px-4 text-slate-600 tabular-nums">#{m.turnOrder || 0}</td>
                        <td className="py-2.5 px-4 text-slate-600 tabular-nums">{m.bypassQuota ?? 0}/{m.maxBypassQuota ?? 3}</td>
                        <td className="py-2.5 px-4 text-right text-slate-900 font-medium tabular-nums">
                          {purchases.filter(p => p.buyerUid === m.uid && p.roomId === selectedRoom.id).length} galon
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <div className="border border-slate-200 rounded-xl overflow-x-auto custom-scrollbar">
                <table className="w-full text-left border-collapse text-sm">
                  <thead>
                    <tr className="bg-slate-50 border-b border-slate-200 text-xs font-medium text-slate-500">
                      <th className="py-2 px-4">Waktu</th>
                      <th className="py-2 px-4">Pembeli</th>
                      <th className="py-2 px-4">Sumber & jenis</th>
                      <th className="py-2 px-4 text-right">Biaya</th>
                      <th className="py-2 px-4 text-right">Bukti</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {purchases.filter(p => p.roomId === selectedRoom.id).length === 0 ? (
                      <tr>
                        <td colSpan={5} className="py-8 text-center text-xs text-slate-400">Belum ada transaksi di kamar ini</td>
                      </tr>
                    ) : (
                      purchases.filter(p => p.roomId === selectedRoom.id).map(p => (
                        <tr key={p.id}>
                          <td className="py-2.5 px-4 text-xs text-slate-500 whitespace-nowrap tabular-nums">{formatDate(p.timestamp)}</td>
                          <td className="py-2.5 px-4 font-medium text-slate-900">
                            <span>{p.buyerName}</span>
                            {p.isDebtPayment && <span className="ml-2 text-[11px] font-medium text-rose-600">Pelunasan</span>}
                          </td>
                          <td className="py-2.5 px-4 text-xs text-slate-600">
                            <div>{p.paymentMethod === 'kas' ? 'Kas kamar' : 'Pribadi'} &middot; {p.gallonType || 'isi_ulang'}</div>
                            {p.description && <div className="text-[11px] text-slate-400 mt-0.5 max-w-[180px] truncate">{p.description}</div>}
                          </td>
                          <td className="py-2.5 px-4 text-right font-medium text-slate-900 tabular-nums whitespace-nowrap">Rp {(p.cost || 0).toLocaleString()}</td>
                          <td className="py-2.5 px-4 text-right">
                            {(p.photoUrls && p.photoUrls.length > 0) || (p.deliveryProofUrls && p.deliveryProofUrls.length > 0) ? (
                              <div className="inline-flex items-center gap-1.5">
                                {p.photoUrls && p.photoUrls.length > 0 && (
                                  <button
                                    type="button"
                                    onClick={() => openProofPreview(p.photoUrls)}
                                    className="inline-flex items-center gap-1 px-2 py-1 rounded-md border border-slate-200 bg-white hover:bg-slate-50 text-xs font-medium text-slate-700 cursor-pointer whitespace-nowrap"
                                  >
                                    <ImageIcon className="w-3.5 h-3.5 text-slate-500" />
                                    <span>Bukti{p.photoUrls.length > 1 ? ` (${p.photoUrls.length})` : ''}</span>
                                  </button>
                                )}
                                {p.deliveryProofUrls && p.deliveryProofUrls.length > 0 && (
                                  <button
                                    type="button"
                                    onClick={() => openProofPreview(p.deliveryProofUrls)}
                                    className="inline-flex items-center gap-1 px-2 py-1 rounded-md border border-emerald-200 bg-emerald-50 hover:bg-emerald-100 text-xs font-medium text-emerald-700 cursor-pointer whitespace-nowrap"
                                  >
                                    <span>Kurir</span>
                                  </button>
                                )}
                              </div>
                            ) : (
                              <span className="text-xs text-slate-400">-</span>
                            )}
                          </td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        )}
      </Modal>

      <Modal isOpen={modalMode === 'edit-room'} onClose={() => setModalMode(null)} title="Atur kamar dan urutan giliran" maxWidth="max-w-4xl">
        {selectedRoom && (() => {
          const roomMembers = sortRoomMembers(users.filter(u => u.roomId === selectedRoom.id));
          const safeIdx = roomMembers.length > 0
            ? (((selectedRoom.currentTurnIndex || 0) % roomMembers.length) + roomMembers.length) % roomMembers.length
            : 0;
          return (
            <div className="space-y-6">
              <form onSubmit={handleUpdateRoom} className="flex flex-col sm:flex-row gap-3 items-end">
                <div className="flex-1 w-full">
                  <label className={labelClass}>Nama kamar</label>
                  <input type="text" value={roomFormData.name} onChange={e => setRoomFormData({ name: e.target.value })} className="panel-input" required />
                </div>
                <GlassButton type="submit" size="md" material="tinted" disabled={actionLoading} className="bg-blue-600 text-white">
                  Simpan nama
                </GlassButton>
              </form>

              <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 pt-5 border-t border-slate-100">
                <div className="space-y-3">
                  <h5 className="text-xs font-semibold text-slate-700">Penghuni aktif (urutan giliran)</h5>
                  <div className="border border-slate-200 rounded-xl divide-y divide-slate-100 max-h-80 overflow-y-auto custom-scrollbar">
                    {roomMembers.length === 0 ? (
                      <p className="text-xs text-slate-400 py-8 text-center">Kamar sedang kosong</p>
                    ) : (
                      roomMembers.map((m, idx) => {
                        const isActive = idx === safeIdx;
                        return (
                          <div key={m.uid} className={`p-3 flex items-center justify-between gap-2 ${isActive ? 'bg-blue-50/70' : 'bg-white'}`}>
                            <div className="flex items-center gap-2.5 min-w-0">
                              <span className="h-6 w-6 rounded-md bg-slate-100 text-xs font-semibold text-slate-700 flex items-center justify-center shrink-0 tabular-nums">
                                {idx + 1}
                              </span>
                              <div className="min-w-0">
                                <p className="text-sm font-medium text-slate-900 truncate">{m.displayName}</p>
                                <p className="text-[11px] text-slate-500">Order #{m.turnOrder || 0}{isActive ? ' · Giliran aktif' : ''}</p>
                              </div>
                            </div>
                            <div className="flex items-center gap-1 shrink-0">
                              <button
                                type="button"
                                aria-label="Naikkan urutan"
                                disabled={idx === 0 || actionLoading}
                                onClick={() => handleReorderMember(roomMembers, idx, 'up')}
                                className="h-7 w-7 rounded-md border border-slate-200 bg-white hover:bg-slate-50 text-slate-600 flex items-center justify-center disabled:opacity-30 cursor-pointer"
                              >
                                <ArrowUp className="w-3.5 h-3.5" />
                              </button>
                              <button
                                type="button"
                                aria-label="Turunkan urutan"
                                disabled={idx === roomMembers.length - 1 || actionLoading}
                                onClick={() => handleReorderMember(roomMembers, idx, 'down')}
                                className="h-7 w-7 rounded-md border border-slate-200 bg-white hover:bg-slate-50 text-slate-600 flex items-center justify-center disabled:opacity-30 cursor-pointer"
                              >
                                <ArrowDown className="w-3.5 h-3.5" />
                              </button>
                              {!isActive && (
                                <button
                                  type="button"
                                  disabled={actionLoading}
                                  onClick={() => handleSetTurnIndex(idx, m.displayName)}
                                  className="px-2 h-7 rounded-md border border-blue-200 bg-blue-50 hover:bg-blue-100 text-blue-700 text-xs font-medium cursor-pointer"
                                >
                                  Set
                                </button>
                              )}
                              <button
                                type="button"
                                aria-label="Keluarkan dari kamar"
                                disabled={actionLoading}
                                onClick={() => toggleRoomMember(m.uid, 'remove')}
                                className="h-7 w-7 rounded-md border border-slate-200 bg-white hover:bg-rose-50 hover:border-rose-200 hover:text-rose-600 text-slate-500 flex items-center justify-center cursor-pointer"
                              >
                                <Trash2 className="w-3.5 h-3.5" />
                              </button>
                            </div>
                          </div>
                        );
                      })
                    )}
                  </div>
                </div>

                <div className="space-y-3">
                  <h5 className="text-xs font-semibold text-slate-700">Siswa tanpa kamar</h5>
                  <div className="border border-slate-200 rounded-xl divide-y divide-slate-100 max-h-80 overflow-y-auto custom-scrollbar">
                    {users.filter(u => u.role === 'student' && !u.roomId).length === 0 ? (
                      <p className="text-xs text-slate-400 py-8 text-center">Semua siswa sudah memiliki kamar</p>
                    ) : (
                      users.filter(u => u.role === 'student' && !u.roomId).map(u => (
                        <div key={u.uid} className="p-3 flex items-center justify-between gap-2 bg-white">
                          <span className="text-sm font-medium text-slate-900 truncate">{u.displayName}</span>
                          <button
                            type="button"
                            disabled={actionLoading}
                            onClick={() => toggleRoomMember(u.uid, 'add')}
                            className="px-3 py-1 rounded-md border border-emerald-200 bg-emerald-50 hover:bg-emerald-100 text-emerald-700 text-xs font-medium cursor-pointer"
                          >
                            Tambah
                          </button>
                        </div>
                      ))
                    )}
                  </div>
                </div>
              </div>
            </div>
          );
        })()}
      </Modal>

      <Modal isOpen={modalMode === 'delete-room'} onClose={() => setModalMode(null)} title="Hapus kamar">
        <div className="space-y-5">
          <p className="text-sm text-slate-600">
            Hapus kamar <strong className="text-slate-900">{selectedRoom?.name}</strong>? Semua penghuni di kamar ini akan dilepas penempatannya.
          </p>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setModalMode(null)} className="px-4 py-2 rounded-lg border border-slate-200 text-sm font-medium text-slate-700 hover:bg-slate-50 cursor-pointer">
              Batal
            </button>
            <GlassButton size="md" material="tinted" disabled={actionLoading} className="bg-rose-600 text-white" onClick={handleDeleteRoom}>
              Hapus kamar
            </GlassButton>
          </div>
        </div>
      </Modal>

      <Modal isOpen={modalMode === 'create-room'} onClose={() => setModalMode(null)} title="Buat kamar baru">
        <form onSubmit={handleCreateRoom} className="space-y-4">
          <div>
            <label className={labelClass}>Nama kamar</label>
            <input type="text" value={roomFormData.name} onChange={e => setRoomFormData({ name: e.target.value })} className="panel-input" placeholder="Contoh: Kamar A-1" required />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setModalMode(null)} className="px-4 py-2 rounded-lg border border-slate-200 text-sm font-medium text-slate-700 hover:bg-slate-50 cursor-pointer">
              Batal
            </button>
            <GlassButton type="submit" size="md" material="tinted" disabled={actionLoading} className="bg-blue-600 text-white">
              Buat kamar
            </GlassButton>
          </div>
        </form>
      </Modal>

      <Modal isOpen={modalMode === 'create-user'} onClose={() => setModalMode(null)} title="Tambah pengguna baru" maxWidth="max-w-2xl">
        <form onSubmit={handleCreateUser} className="space-y-5">
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div><label className={labelClass}>Nama lengkap</label><input type="text" required value={userFormData.displayName} onChange={e => setUserFormData({ ...userFormData, displayName: e.target.value })} className="panel-input" placeholder="Budi Santoso" /></div>
            <div><label className={labelClass}>WhatsApp</label><input type="tel" required value={userFormData.phoneNumber} onChange={e => setUserFormData({ ...userFormData, phoneNumber: e.target.value })} className="panel-input" placeholder="0812..." /></div>
            <div><label className={labelClass}>Email</label><input type="email" required value={userFormData.email} onChange={e => setUserFormData({ ...userFormData, email: e.target.value })} className="panel-input" /></div>
            <div><label className={labelClass}>Kata sandi</label><input type="password" required value={userFormData.password} onChange={e => setUserFormData({ ...userFormData, password: e.target.value })} className="panel-input" /></div>
            <div>
              <label className={labelClass}>Role</label>
              <AnimatedSelect
                label="Role"
                value={userFormData.role}
                onChange={(val) => setUserFormData({ ...userFormData, role: val as UserRole })}
                options={[
                  { value: 'student', label: 'Penghuni (student)' },
                  { value: 'tukang_galon', label: 'Kurir (tukang_galon)' },
                  { value: 'admin', label: 'Administrator' }
                ]}
              />
            </div>
            <div>
              <label className={labelClass}>Kamar</label>
              <AnimatedSelect
                label="Kamar"
                value={userFormData.roomId || ''}
                onChange={(val) => setUserFormData({ ...userFormData, roomId: val })}
                options={[{ value: '', label: 'Belum ada kamar' }, ...rooms.map(r => ({ value: r.id, label: r.name }))]}
              />
            </div>
          </div>

          <div className="grid grid-cols-2 md:grid-cols-5 gap-3 pt-4 border-t border-slate-100">
            <div><label className={labelClass}>Urutan</label><input type="number" value={userFormData.turnOrder} onChange={e => setUserFormData({ ...userFormData, turnOrder: Number(e.target.value) })} className="panel-input" /></div>
            <div><label className={labelClass}>Kuota</label><input type="number" value={userFormData.bypassQuota} onChange={e => setUserFormData({ ...userFormData, bypassQuota: Number(e.target.value) })} className="panel-input" /></div>
            <div><label className={labelClass}>Max kuota</label><input type="number" value={userFormData.maxBypassQuota} onChange={e => setUserFormData({ ...userFormData, maxBypassQuota: Number(e.target.value) })} className="panel-input" /></div>
            <div><label className={labelClass}>Skip point</label><input type="number" value={userFormData.skipCredits} onChange={e => setUserFormData({ ...userFormData, skipCredits: Number(e.target.value) })} className="panel-input" /></div>
            <div><label className={labelClass}>Utang</label><input type="number" value={userFormData.bypassDebt} onChange={e => setUserFormData({ ...userFormData, bypassDebt: Number(e.target.value) })} className="panel-input" /></div>
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setModalMode(null)} className="px-4 py-2 rounded-lg border border-slate-200 text-sm font-medium text-slate-700 hover:bg-slate-50 cursor-pointer">Batal</button>
            <GlassButton type="submit" size="md" material="tinted" disabled={actionLoading} className="bg-blue-600 text-white">
              Simpan pengguna
            </GlassButton>
          </div>
        </form>
      </Modal>

      <Modal isOpen={modalMode === 'edit'} onClose={() => setModalMode(null)} title="Edit data pengguna" maxWidth="max-w-2xl">
        {selectedUser && (
          <form onSubmit={handleUpdateUser} className="space-y-5">
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div><label className={labelClass}>Nama lengkap</label><input type="text" value={userFormData.displayName} onChange={e => setUserFormData({ ...userFormData, displayName: e.target.value })} className="panel-input" /></div>
              <div><label className={labelClass}>WhatsApp</label><input type="tel" value={userFormData.phoneNumber} onChange={e => setUserFormData({ ...userFormData, phoneNumber: e.target.value })} className="panel-input" /></div>
              <div>
                <label className={labelClass}>Role</label>
                <AnimatedSelect
                  label="Role"
                  value={userFormData.role}
                  onChange={(val) => setUserFormData({ ...userFormData, role: val as UserRole })}
                  options={[
                    { value: 'student', label: 'Penghuni (student)' },
                    { value: 'tukang_galon', label: 'Kurir (tukang_galon)' },
                    { value: 'admin', label: 'Administrator' }
                  ]}
                />
              </div>
              <div>
                <label className={labelClass}>Kamar</label>
                <AnimatedSelect
                  label="Kamar"
                  value={userFormData.roomId || ''}
                  onChange={(val) => setUserFormData({ ...userFormData, roomId: val })}
                  options={[{ value: '', label: 'Belum ada kamar' }, ...rooms.map(r => ({ value: r.id, label: r.name }))]}
                />
              </div>
              <div className="md:col-span-2">
                <label className={labelClass}>Email</label>
                <input type="text" value={userFormData.email} disabled className="panel-input bg-slate-50 text-slate-400 cursor-not-allowed" />
              </div>
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-7 gap-3 pt-4 border-t border-slate-100">
              <div><label className={labelClass}>Urutan</label><input type="number" value={userFormData.turnOrder} onChange={e => setUserFormData({ ...userFormData, turnOrder: Number(e.target.value) })} className="panel-input" /></div>
              <div><label className={labelClass}>Kuota</label><input type="number" value={userFormData.bypassQuota} onChange={e => setUserFormData({ ...userFormData, bypassQuota: Number(e.target.value) })} className="panel-input" /></div>
              <div><label className={labelClass}>Max</label><input type="number" value={userFormData.maxBypassQuota} onChange={e => setUserFormData({ ...userFormData, maxBypassQuota: Number(e.target.value) })} className="panel-input" /></div>
              <div><label className={labelClass}>Skip</label><input type="number" value={userFormData.skipCredits} onChange={e => setUserFormData({ ...userFormData, skipCredits: Number(e.target.value) })} className="panel-input" /></div>
              <div><label className={labelClass}>Utang</label><input type="number" value={userFormData.bypassDebt} onChange={e => setUserFormData({ ...userFormData, bypassDebt: Number(e.target.value) })} className="panel-input" /></div>
              <div className="col-span-2 sm:col-span-1 md:col-span-2">
                <label className={labelClass}>Status</label>
                <AnimatedSelect
                  label="Status"
                  value={userFormData.status}
                  onChange={(val) => setUserFormData({ ...userFormData, status: (val || 'aktif') as 'aktif' | 'cuti' })}
                  options={[
                    { value: 'aktif', label: 'Aktif' },
                    { value: 'cuti', label: 'Cuti' }
                  ]}
                  className="w-full"
                />
              </div>
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={() => setModalMode(null)} className="px-4 py-2 rounded-lg border border-slate-200 text-sm font-medium text-slate-700 hover:bg-slate-50 cursor-pointer">Batal</button>
              <GlassButton type="submit" size="md" material="tinted" disabled={actionLoading} className="bg-blue-600 text-white">
                Simpan perubahan
              </GlassButton>
            </div>
          </form>
        )}
      </Modal>

      <Modal isOpen={modalMode === 'user-detail'} onClose={() => setModalMode(null)} title="Detail pengguna" maxWidth="max-w-2xl">
        {selectedUser && (
          <div className="space-y-5">
            <div className="flex items-center gap-3">
              <div className="h-12 w-12 rounded-full bg-slate-100 border border-slate-200 flex items-center justify-center text-base font-semibold text-slate-700 overflow-hidden shrink-0">
                {selectedUser.photoUrl ? <img src={selectedUser.photoUrl} alt={selectedUser.displayName} className="w-full h-full object-cover" /> : selectedUser.displayName.charAt(0)}
              </div>
              <div>
                <h4 className="text-base font-semibold text-slate-900">{selectedUser.displayName}</h4>
                <p className="text-xs text-slate-500">{selectedUser.email}</p>
              </div>
            </div>

            <div className="grid grid-cols-3 gap-3 text-center">
              <div className="rounded-xl border border-slate-200 p-3">
                <p className="text-xs text-slate-500 mb-2">Kuota bypass</p>
                <div className="flex items-center justify-center gap-2">
                  <button type="button" onClick={() => updateDoc(doc(db, 'users', selectedUser.uid), { bypassQuota: Math.max(0, (selectedUser.bypassQuota || 0) - 1) })} className="h-7 w-7 rounded-md border border-slate-200 hover:bg-slate-50 cursor-pointer">-</button>
                  <span className="text-base font-semibold tabular-nums">{selectedUser.bypassQuota || 0}</span>
                  <button type="button" onClick={() => updateDoc(doc(db, 'users', selectedUser.uid), { bypassQuota: (selectedUser.bypassQuota || 0) + 1 })} className="h-7 w-7 rounded-md border border-slate-200 hover:bg-slate-50 cursor-pointer">+</button>
                </div>
              </div>
              <div className="rounded-xl border border-slate-200 p-3">
                <p className="text-xs text-slate-500 mb-2">Skip point</p>
                <div className="flex items-center justify-center gap-2">
                  <button type="button" onClick={() => updateDoc(doc(db, 'users', selectedUser.uid), { skipCredits: Math.max(0, (selectedUser.skipCredits || 0) - 1) })} className="h-7 w-7 rounded-md border border-slate-200 hover:bg-slate-50 cursor-pointer">-</button>
                  <span className="text-base font-semibold text-emerald-700 tabular-nums">{selectedUser.skipCredits || 0}</span>
                  <button type="button" onClick={() => updateDoc(doc(db, 'users', selectedUser.uid), { skipCredits: (selectedUser.skipCredits || 0) + 1 })} className="h-7 w-7 rounded-md border border-slate-200 hover:bg-slate-50 cursor-pointer">+</button>
                </div>
              </div>
              <div className="rounded-xl border border-slate-200 p-3">
                <p className="text-xs text-slate-500 mb-2">Utang galon</p>
                <div className="flex items-center justify-center gap-2">
                  <button type="button" onClick={() => updateDoc(doc(db, 'users', selectedUser.uid), { bypassDebt: Math.max(0, (selectedUser.bypassDebt || 0) - 1) })} className="h-7 w-7 rounded-md border border-slate-200 hover:bg-slate-50 cursor-pointer">-</button>
                  <span className="text-base font-semibold text-rose-700 tabular-nums">{selectedUser.bypassDebt || 0}</span>
                  <button type="button" onClick={() => updateDoc(doc(db, 'users', selectedUser.uid), { bypassDebt: (selectedUser.bypassDebt || 0) + 1 })} className="h-7 w-7 rounded-md border border-slate-200 hover:bg-slate-50 cursor-pointer">+</button>
                </div>
              </div>
            </div>

            <div className="space-y-2">
              <h5 className="text-xs font-semibold text-slate-700">Riwayat transaksi penghuni</h5>
              <div className="border border-slate-200 rounded-xl overflow-auto max-h-56 custom-scrollbar">
                <table className="w-full text-left border-collapse text-sm">
                  <thead>
                    <tr className="bg-slate-50 border-b border-slate-200 text-xs font-medium text-slate-500 sticky top-0">
                      <th className="py-2 px-3">Waktu</th>
                      <th className="py-2 px-3">Kamar</th>
                      <th className="py-2 px-3 text-right">Biaya</th>
                      <th className="py-2 px-3 text-right">Bukti</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {purchases.filter(p => p.buyerUid === selectedUser.uid).length === 0 ? (
                      <tr>
                        <td colSpan={4} className="py-6 text-center text-xs text-slate-400">Belum ada transaksi oleh penghuni ini</td>
                      </tr>
                    ) : (
                      purchases.filter(p => p.buyerUid === selectedUser.uid).map(p => (
                        <tr key={p.id}>
                          <td className="py-2 px-3 text-xs text-slate-500 whitespace-nowrap tabular-nums">{formatDate(p.timestamp)}</td>
                          <td className="py-2 px-3 text-xs font-medium text-slate-800">{p.roomName}</td>
                          <td className="py-2 px-3 text-right text-xs font-medium text-slate-900 tabular-nums whitespace-nowrap">Rp {(p.cost || 0).toLocaleString()}</td>
                          <td className="py-2 px-3 text-right">
                            {(p.photoUrls && p.photoUrls.length > 0) || (p.deliveryProofUrls && p.deliveryProofUrls.length > 0) ? (
                              <div className="inline-flex items-center gap-1.5">
                                {p.photoUrls && p.photoUrls.length > 0 && (
                                  <button
                                    type="button"
                                    onClick={() => openProofPreview(p.photoUrls)}
                                    className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border border-slate-200 bg-white hover:bg-slate-50 text-xs font-medium text-slate-700 cursor-pointer whitespace-nowrap"
                                  >
                                    <ImageIcon className="w-3 h-3 text-slate-500" />
                                    <span>Bukti{p.photoUrls.length > 1 ? ` (${p.photoUrls.length})` : ''}</span>
                                  </button>
                                )}
                                {p.deliveryProofUrls && p.deliveryProofUrls.length > 0 && (
                                  <button
                                    type="button"
                                    onClick={() => openProofPreview(p.deliveryProofUrls)}
                                    className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border border-emerald-200 bg-emerald-50 hover:bg-emerald-100 text-xs font-medium text-emerald-700 cursor-pointer whitespace-nowrap"
                                  >
                                    <span>Kurir</span>
                                  </button>
                                )}
                              </div>
                            ) : (
                              <span className="text-xs text-slate-400">-</span>
                            )}
                          </td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
            </div>

            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => openUserAction(selectedUser, 'edit')} className="px-4 py-2 rounded-lg border border-slate-200 text-sm font-medium text-slate-700 hover:bg-slate-50 cursor-pointer">
                Edit lengkap
              </button>
              <GlassButton size="md" material="tinted" className="bg-blue-600 text-white" onClick={() => setModalMode(null)}>
                Tutup
              </GlassButton>
            </div>
          </div>
        )}
      </Modal>

      <Modal isOpen={modalMode === 'delete'} onClose={() => setModalMode(null)} title="Hapus pengguna">
        <div className="space-y-5">
          <p className="text-sm text-slate-600">
            Hapus permanen akun <strong className="text-slate-900">{selectedUser?.displayName}</strong>?
          </p>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setModalMode(null)} className="px-4 py-2 rounded-lg border border-slate-200 text-sm font-medium text-slate-700 hover:bg-slate-50 cursor-pointer">Batal</button>
            <GlassButton size="md" material="tinted" disabled={actionLoading} className="bg-rose-600 text-white" onClick={handleDeleteUser}>
              Hapus akun
            </GlassButton>
          </div>
        </div>
      </Modal>

      <Modal isOpen={previewPhotos !== null} onClose={() => { setPreviewPhotos(null); setActivePreviewIdx(0); }} title="Bukti foto" maxWidth="max-w-3xl">
        {previewPhotos && (
          <div className="space-y-4">
            <div
              className="relative overflow-hidden rounded-xl border border-slate-200 bg-slate-50"
              onTouchStart={onTouchStart}
              onTouchMove={onTouchMove}
              onTouchEnd={onTouchEnd}
            >
              <div className="flex transition-transform duration-300" style={{ transform: `translateX(-${activePreviewIdx * 100}%)` }}>
                {previewPhotos.map((img, idx) => (
                  <div key={idx} className="min-w-full flex justify-center items-center p-4">
                    <img src={img} alt={`Bukti ${idx + 1}`} className="max-w-full max-h-[60vh] object-contain rounded-lg" />
                  </div>
                ))}
              </div>
              {previewPhotos.length > 1 && (
                <>
                  <button type="button" aria-label="Sebelumnya" onClick={() => setActivePreviewIdx((activePreviewIdx - 1 + previewPhotos.length) % previewPhotos.length)} className="absolute left-3 top-1/2 -translate-y-1/2 h-9 w-9 rounded-full bg-white border border-slate-200 shadow-sm text-slate-700 flex items-center justify-center cursor-pointer">
                    <ChevronLeft className="w-4 h-4" />
                  </button>
                  <button type="button" aria-label="Selanjutnya" onClick={() => setActivePreviewIdx((activePreviewIdx + 1) % previewPhotos.length)} className="absolute right-3 top-1/2 -translate-y-1/2 h-9 w-9 rounded-full bg-white border border-slate-200 shadow-sm text-slate-700 flex items-center justify-center cursor-pointer">
                    <ChevronRight className="w-4 h-4" />
                  </button>
                </>
              )}
            </div>
            <div className="flex items-center justify-between">
              <span className="text-xs text-slate-500 tabular-nums">Foto {activePreviewIdx + 1} dari {previewPhotos.length}</span>
              <GlassButton size="sm" onClick={() => { setPreviewPhotos(null); setActivePreviewIdx(0); }}>
                Tutup
              </GlassButton>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
};

export default AdminDashboard;
