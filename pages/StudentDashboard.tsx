import React, { useState, useEffect, useMemo, useRef } from 'react';
import { db } from '../firebase';
import { doc, getDoc, onSnapshot, updateDoc, collection, addDoc, serverTimestamp, query, where, orderBy, increment } from 'firebase/firestore';
import { UserProfile, Room, PurchaseHistory, DeliveryOrder, StudentStatus } from '../types';
import Modal from '../components/Modal';
import AnimatedSelect from '../components/AnimatedSelect';
import AndroidAppBanner from '../components/AndroidAppBanner';
import { useToast } from '../context/ToastContext';
import { sendWA } from '../utils/whatsapp';
import { useApp } from '../App';
import {
  GlassButton,
  GlassActionButton,
  GlassTabs,
  GlassSlideToConfirm
} from '@/components/liquid-glass';
import { GlassInput } from '@/components/liquid-glass/glass-input';
import { Switch } from '@/components/liquid-glass/controls/Switch';
import {
  AlertTriangle,
  Camera,
  ChevronLeft,
  ChevronRight,
  Clock,
  Image as ImageIcon,
  Repeat,
  Trash2,
  Truck
} from 'lucide-react';

interface StudentDashboardProps {
  user: UserProfile;
}

const sortRoomMembers = (list: UserProfile[]) =>
  [...list].sort((a, b) => ((a.turnOrder || 0) - (b.turnOrder || 0)) || a.uid.localeCompare(b.uid));

const StudentDashboard: React.FC<StudentDashboardProps> = ({ user }) => {
  const { showToast } = useToast();
  const { settings } = useApp();
  const [room, setRoom] = useState<Room | null>(null);
  const [members, setMembers] = useState<UserProfile[]>([]);
  const [history, setHistory] = useState<PurchaseHistory[]>([]);
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [isCompressing, setIsCompressing] = useState(false);

  const [selectedPhotos, setSelectedPhotos] = useState<string[]>([]);
  const [purchaseCost, setPurchaseCost] = useState<number>(6000);
  const [description, setDescription] = useState<string>('');
  const [gallonType, setGallonType] = useState<string>('isi_ulang');
  const [paymentMethod, setPaymentMethod] = useState<'pribadi' | 'kas'>('pribadi');
  const [reportingEmpty, setReportingEmpty] = useState(false);
  const [confirmingReceipt, setConfirmingReceipt] = useState(false);

  const [viewingImages, setViewingImages] = useState<string[] | null>(null);
  const [activeViewIdx, setActiveViewIdx] = useState(0);

  const [isBypassModalOpen, setIsBypassModalOpen] = useState(false);
  const [isStatsModalOpen, setIsStatsModalOpen] = useState(false);
  const [isMethodModalOpen, setIsMethodModalOpen] = useState(false);
  const [isInsightModalOpen, setIsInsightModalOpen] = useState(false);
  const [insightTab, setInsightTab] = useState<'helping' | 'borrowing'>('helping');

  const [isDeliveryEnabled, setIsDeliveryEnabled] = useState(false);
  const [selectedTukang, setSelectedTukang] = useState<UserProfile | null>(null);

  const [bypassing, setBypassing] = useState(false);
  const [activeDelivery, setActiveDelivery] = useState<DeliveryOrder | null>(null);
  const [availableTukang, setAvailableTukang] = useState<UserProfile[]>([]);
  const [togglingStatus, setTogglingStatus] = useState(false);

  const touchStart = useRef<number | null>(null);
  const touchEnd = useRef<number | null>(null);
  const submittingRef = useRef(false);

  const formatDate = (ts: any, full = false) => {
    if (!ts) return 'Baru saja';
    const date = ts.toDate ? ts.toDate() : new Date(ts.seconds * 1000);
    return date.toLocaleString('id-ID', {
      day: 'numeric',
      month: 'short',
      year: full ? 'numeric' : undefined,
      hour: '2-digit',
      minute: '2-digit'
    });
  };

  const isCurrentMonth = (ts: any) => {
    if (!ts) return true;
    const date = ts.toDate ? ts.toDate() : new Date(ts.seconds * 1000);
    const now = new Date();
    return date.getMonth() === now.getMonth() && date.getFullYear() === now.getFullYear();
  };

  useEffect(() => {
    if (!user.roomId) {
      setLoading(false);
      return;
    }

    const unsubRoom = onSnapshot(doc(db, 'rooms', user.roomId), (snapshot) => {
      if (!snapshot.exists()) return;
      setRoom({ ...snapshot.data(), id: snapshot.id } as Room);
    });

    const qMembers = query(collection(db, 'users'), where('roomId', '==', user.roomId));
    const unsubMembers = onSnapshot(qMembers, (snapshot) => {
      const membersData = snapshot.docs.map(d => ({ ...d.data(), uid: d.id } as UserProfile));
      setMembers(sortRoomMembers(membersData));
      setLoading(false);
    });

    const qHistory = query(
      collection(db, 'purchases'),
      where('roomId', '==', user.roomId),
      orderBy('timestamp', 'desc')
    );
    const unsubHistory = onSnapshot(qHistory, (snapshot) => {
      setHistory(snapshot.docs.map(d => {
        const data = d.data();
        let photoUrls = data.photoUrls;
        if (!Array.isArray(photoUrls)) {
          photoUrls = data.photoUrl ? [data.photoUrl] : [];
        }
        return { ...data, id: d.id, photoUrls } as PurchaseHistory;
      }));
    });

    const qDeliveries = query(
      collection(db, 'delivery_orders'),
      where('roomId', '==', user.roomId),
      where('status', 'in', ['pending', 'processing', 'delivered'])
    );
    const unsubDeliveries = onSnapshot(qDeliveries, (snapshot) => {
      if (!snapshot.empty) {
        setActiveDelivery({ ...snapshot.docs[0].data(), id: snapshot.docs[0].id } as DeliveryOrder);
      } else {
        setActiveDelivery(null);
      }
    });

    const qTukang = query(
      collection(db, 'users'),
      where('role', '==', 'tukang_galon'),
      where('isOnline', '==', true)
    );
    const unsubTukang = onSnapshot(qTukang, (snapshot) => {
      setAvailableTukang(snapshot.docs.map(d => ({ ...d.data(), uid: d.id } as UserProfile)));
    });

    return () => {
      unsubRoom();
      unsubMembers();
      unsubHistory();
      unsubDeliveries();
      unsubTukang();
    };
  }, [user.roomId]);

  const currentMonthHistory = useMemo(() => history.filter(h => isCurrentMonth(h.timestamp)), [history]);
  const currentMonthSpend = useMemo(() => currentMonthHistory.reduce((acc, h) => acc + (h.cost || 0), 0), [currentMonthHistory]);
  const totalRoomSpend = useMemo(() => history.reduce((acc, h) => acc + (h.cost || 0), 0), [history]);

  const stats = useMemo(() => {
    const buyerCounts: { [name: string]: number } = {};
    const helperCounts: { [name: string]: number } = {};
    const helpeeCounts: { [name: string]: number } = {};

    history.forEach(h => {
      buyerCounts[h.buyerName] = (buyerCounts[h.buyerName] || 0) + 1;
    });

    members.forEach(m => {
      if (m.helpedBy) {
        (Object.entries(m.helpedBy) as [string, any][]).forEach(([, data]) => {
          helpeeCounts[data.name] = (helpeeCounts[data.name] || 0) + data.count;
          helperCounts[m.displayName] = (helperCounts[m.displayName] || 0) + data.count;
        });
      }
    });

    return {
      topBuyer: Object.entries(buyerCounts).sort((a, b) => b[1] - a[1])[0],
      topHelper: Object.entries(helperCounts).sort((a, b) => b[1] - a[1])[0],
      mostHelped: Object.entries(helpeeCounts).sort((a, b) => b[1] - a[1])[0],
    };
  }, [history, members]);

  const compressImage = (file: File): Promise<string> =>
    new Promise((resolve) => {
      const reader = new FileReader();
      reader.onload = (event) => {
        const img = new Image();
        img.src = event.target?.result as string;
        img.onload = () => {
          const canvas = document.createElement('canvas');
          const MAX_SIZE = 800;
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
            resolve(canvas.toDataURL('image/jpeg', 0.6));
          }
        };
      };
      reader.readAsDataURL(file);
    });

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = e.target.files;
    if (!files || files.length === 0) return;
    setIsCompressing(true);
    const newPhotos: string[] = [];
    for (let i = 0; i < files.length; i++) {
      const compressed = await compressImage(files[i]);
      newPhotos.push(compressed);
    }
    setSelectedPhotos(prev => [...prev, ...newPhotos]);
    setIsCompressing(false);
  };

  const removePhoto = (index: number) => {
    setSelectedPhotos(prev => prev.filter((_, i) => i !== index));
  };

  const handleFinalSubmit = async () => {
    if (submittingRef.current) return;
    if (selectedPhotos.length === 0 || !room || members.length === 0) {
      showToast('Harap unggah bukti foto', 'error');
      throw new Error('Harap unggah bukti foto');
    }

    if (isDeliveryEnabled && !selectedTukang) {
      showToast('Harap pilih kurir atau nonaktifkan jasa kurir', 'error');
      throw new Error('Harap pilih kurir');
    }

    submittingRef.current = true;
    setUploading(true);
    try {
      const freshRoomSnap = await getDoc(doc(db, 'rooms', room.id));
      if (!freshRoomSnap.exists()) {
        showToast('Data kamar tidak ditemukan', 'error');
        throw new Error('Data kamar tidak ditemukan');
      }
      const freshRoom = { ...freshRoomSnap.data(), id: freshRoomSnap.id } as Room;
      const activeIdx = (((freshRoom.currentTurnIndex || 0) % members.length) + members.length) % members.length;
      const activeTurnMember = members[activeIdx];

      if (!activeTurnMember || activeTurnMember.uid !== user.uid) {
        showToast('Giliran sudah berubah. Saat ini bukan giliran Anda.', 'error');
        setIsMethodModalOpen(false);
        throw new Error('Bukan giliran Anda');
      }

      const currentBuyer = members.find(m => m.uid === user.uid) || user;
      const isPayingDebt = (currentBuyer.bypassDebt || 0) > 0;

      const purchaseData: any = {
        buyerUid: currentBuyer.uid,
        buyerName: currentBuyer.displayName,
        roomId: freshRoom.id,
        roomName: freshRoom.name,
        photoUrls: selectedPhotos,
        timestamp: serverTimestamp(),
        cost: purchaseCost,
        description: description,
        isBypassTask: !!freshRoom.lastBypasserUid,
        isDebtPayment: isPayingDebt,
        deliveryType: isDeliveryEnabled ? 'courier' : 'self',
        paymentMethod: paymentMethod,
        gallonType: gallonType
      };

      const purchaseRef = await addDoc(collection(db, 'purchases'), purchaseData);

      if (isDeliveryEnabled && selectedTukang) {
        const isBroadcast = selectedTukang.uid === 'broadcast';
        const orderData: any = {
          roomId: freshRoom.id,
          roomName: freshRoom.name,
          buyerUid: currentBuyer.uid,
          buyerName: currentBuyer.displayName,
          status: 'pending',
          cost: purchaseCost,
          description: description,
          timestamp: serverTimestamp(),
          tukangGalonUid: isBroadcast ? null : selectedTukang.uid,
          tukangGalonName: isBroadcast ? 'Siapa Saja' : selectedTukang.displayName,
          photoUrls: selectedPhotos,
          purchaseId: purchaseRef.id
        };
        await addDoc(collection(db, 'delivery_orders'), orderData);

        if (settings?.isWANotificationsEnabled) {
          const waMessage = `*PESANAN GALON BARU*\n---\nKamar: ${freshRoom.name}\nPemesan: ${currentBuyer.displayName}\nBiaya: Rp ${purchaseCost.toLocaleString()}\nCatatan: ${description || '-'}\n---\nMohon diproses melalui web: https://galonasrama.vercel.app`;
          if (isBroadcast) {
            availableTukang.forEach(t => { if (t.phoneNumber) sendWA(t.phoneNumber, waMessage); });
          } else if (selectedTukang.phoneNumber) {
            sendWA(selectedTukang.phoneNumber, waMessage);
          }
        }
      }

      let nextMemberName = '';
      let nextUserToNotify: UserProfile | undefined;

      if (isPayingDebt) {
        await updateDoc(doc(db, 'users', currentBuyer.uid), { bypassDebt: increment(-1) });
        await updateDoc(doc(db, 'rooms', freshRoom.id), {
          waterStatus: 'available',
          waterReportedBy: null,
          waterReportedAt: null
        });
        const currentDebt = currentBuyer.bypassDebt || 0;
        nextUserToNotify = currentBuyer;
        if (currentDebt > 1) {
          showToast(`1 utang galon terbayar. Sisa utang: ${currentDebt - 1}`);
        } else {
          showToast('Utang lunas. Sekarang giliran reguler Anda.');
        }
      } else {
        let nextIndex;
        let isCycleCompleted = false;

        if (freshRoom.lastBypasserUid) {
          const bypasserIdx = members.findIndex(m => m.uid === freshRoom.lastBypasserUid);
          nextIndex = bypasserIdx !== -1 ? (bypasserIdx + 1) % members.length : (activeIdx + 1) % members.length;
        } else {
          nextIndex = (activeIdx + 1) % members.length;
        }

        let skipLoopCount = 0;
        while ((members[nextIndex].skipCredits > 0 || members[nextIndex].status === 'cuti') && skipLoopCount < members.length) {
          const skippedUser = members[nextIndex];
          if (skippedUser.skipCredits > 0) {
            await updateDoc(doc(db, 'users', skippedUser.uid), { skipCredits: increment(-1) });
          }
          if (nextIndex === members.length - 1) isCycleCompleted = true;
          nextIndex = (nextIndex + 1) % members.length;
          skipLoopCount++;
        }

        if (!isCycleCompleted && activeIdx === members.length - 1) isCycleCompleted = true;

        const roomUpdate: any = {
          lastBypasserUid: null,
          currentTurnIndex: nextIndex,
          waterStatus: 'available',
          waterReportedBy: null,
          waterReportedAt: null
        };
        if (isCycleCompleted) roomUpdate.cycleCount = increment(1);
        await updateDoc(doc(db, 'rooms', freshRoom.id), roomUpdate);

        nextMemberName = members[nextIndex].displayName;
        nextUserToNotify = members[nextIndex];
        showToast(`Tersimpan. Giliran selanjutnya: ${nextMemberName}`);
      }

      if (nextUserToNotify && nextUserToNotify.phoneNumber && settings?.isWANotificationsEnabled) {
        const currentDebtDisplay = (nextUserToNotify.uid === currentBuyer.uid && isPayingDebt && (currentBuyer.bypassDebt || 0) > 1)
          ? `(Sisa utang: ${(currentBuyer.bypassDebt || 0) - 1} galon)`
          : '';
        const turnMessage = `*GANTI GILIRAN GALON*\n---\nHalo *${nextUserToNotify.displayName}*, giliran Anda untuk membeli galon di *${freshRoom.name}* telah tiba ${currentDebtDisplay}.\n\nUpload bukti di: https://galonasrama.vercel.app`;
        sendWA(nextUserToNotify.phoneNumber, turnMessage);
      }

      setIsMethodModalOpen(false);
      setSelectedPhotos([]);
      setSelectedTukang(null);
      setIsDeliveryEnabled(false);
      setPurchaseCost(6000);
      setDescription('');
    } catch (err: any) {
      if (err?.message && err.message !== 'Bukan giliran Anda') {
        showToast(err.message, 'error');
      }
      throw err;
    } finally {
      submittingRef.current = false;
      setUploading(false);
    }
  };

  const handleBypassTurn = async (substituteUid: string) => {
    if (!room || members.length === 0) return;
    setBypassing(true);
    try {
      const freshRoomSnap = await getDoc(doc(db, 'rooms', room.id));
      if (!freshRoomSnap.exists()) {
        showToast('Data kamar tidak ditemukan', 'error');
        return;
      }
      const freshRoom = { ...freshRoomSnap.data(), id: freshRoomSnap.id } as Room;
      const activeIdx = (((freshRoom.currentTurnIndex || 0) % members.length) + members.length) % members.length;
      const activeTurnMember = members[activeIdx];
      if (!activeTurnMember || activeTurnMember.uid !== user.uid) {
        showToast('Giliran sudah berubah. Saat ini bukan giliran Anda.', 'error');
        setIsBypassModalOpen(false);
        return;
      }

      const substituteIndex = members.findIndex(m => m.uid === substituteUid);
      const substitute = members[substituteIndex];
      if (!substitute) throw new Error('Pengganti tidak ditemukan');

      await updateDoc(doc(db, 'rooms', freshRoom.id), {
        currentTurnIndex: substituteIndex,
        lastBypasserUid: user.uid
      });

      const helpeeUpdate: any = {
        bypassQuota: increment(-1),
        bypassDebt: increment(1)
      };
      helpeeUpdate[`borrowedFrom.${substituteUid}`] = {
        name: substitute.displayName,
        count: (user.borrowedFrom?.[substituteUid]?.count || 0) + 1,
        lastDate: serverTimestamp()
      };
      await updateDoc(doc(db, 'users', user.uid), helpeeUpdate);

      const helperUpdate: any = { skipCredits: increment(1) };
      helperUpdate[`helpedBy.${user.uid}`] = {
        name: user.displayName,
        count: (substitute.helpedBy?.[user.uid]?.count || 0) + 1,
        lastDate: serverTimestamp()
      };
      await updateDoc(doc(db, 'users', substituteUid), helperUpdate);

      if (substitute.phoneNumber && settings?.isWANotificationsEnabled) {
        const bypassMsg = `*BYPASS GILIRAN*\n---\nHalo *${substitute.displayName}*, *${user.displayName}* melakukan bypass di *${freshRoom.name}*.\n\nMohon bantuannya untuk membeli galon.`;
        sendWA(substitute.phoneNumber, bypassMsg);
      }

      setIsBypassModalOpen(false);
      showToast('Bypass berhasil. Anda mendapat utang 1 galon.');
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setBypassing(false);
    }
  };

  const handleReportWaterEmpty = async () => {
    if (!room) return;
    if (!confirm('Laporkan air galon di kamar ini sudah habis?')) return;
    setReportingEmpty(true);
    try {
      await updateDoc(doc(db, 'rooms', room.id), {
        waterStatus: 'empty',
        waterReportedBy: user.displayName,
        waterReportedAt: serverTimestamp()
      });

      if (activeMember && activeMember.phoneNumber && settings?.isWANotificationsEnabled) {
        const msg = `*AIR GALON HABIS*\n---\nHalo *${activeMember.displayName}*, *${user.displayName}* melaporkan air galon di *${room.name}* habis.\n\nMohon segera beli atau pesan di: https://galonasrama.vercel.app`;
        sendWA(activeMember.phoneNumber, msg);
      }
      showToast('Laporan air galon habis terkirim');
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setReportingEmpty(false);
    }
  };

  const handleConfirmDeliveryReceived = async () => {
    if (!activeDelivery) return;
    setConfirmingReceipt(true);
    try {
      await updateDoc(doc(db, 'delivery_orders', activeDelivery.id), {
        status: 'completed',
        completedAt: serverTimestamp()
      });
      if (room) {
        await updateDoc(doc(db, 'rooms', room.id), {
          waterStatus: 'available',
          waterReportedBy: null,
          waterReportedAt: null
        });
      }
      showToast('Galon dikonfirmasi telah diterima');
    } catch (err: any) {
      showToast(err.message, 'error');
      throw err;
    } finally {
      setConfirmingReceipt(false);
    }
  };

  const handleCancelDeliveryOrder = async () => {
    if (!activeDelivery) return;
    if (!confirm('Batalkan pesanan kurir ini?')) return;
    try {
      await updateDoc(doc(db, 'delivery_orders', activeDelivery.id), {
        status: 'cancelled',
        cancelReason: 'Dibatalkan oleh pemesan kamar'
      });
      showToast('Pesanan kurir dibatalkan');
    } catch (err: any) {
      showToast(err.message, 'error');
    }
  };

  const handleSettleCash = async (helpeeUid: string, helpeeName: string) => {
    if (!confirm(`Konfirmasi bahwa ${helpeeName} sudah melunasi 1 utang galon via tunai/transfer?`)) return;
    try {
      await updateDoc(doc(db, 'users', user.uid), { skipCredits: increment(-1) });
      await updateDoc(doc(db, 'users', helpeeUid), { bypassDebt: increment(-1) });

      const targetUser = members.find(m => m.uid === helpeeUid);
      if (targetUser && targetUser.phoneNumber && settings?.isWANotificationsEnabled) {
        sendWA(targetUser.phoneNumber, `*PELUNASAN UTANG TUNAI*\n---\nHalo *${helpeeName}*, *${user.displayName}* mengonfirmasi 1 utang galon Anda telah lunas.`);
      }
      showToast(`Pelunasan tunai dari ${helpeeName} tercatat`);
    } catch (err: any) {
      showToast(err.message, 'error');
    }
  };

  const handleToggleStatus = async (checked: boolean) => {
    if (togglingStatus) return;
    setTogglingStatus(true);
    try {
      const newStatus: StudentStatus = checked ? 'cuti' : 'aktif';
      await updateDoc(doc(db, 'users', user.uid), { status: newStatus });

      if (newStatus === 'cuti' && room && members.length > 0) {
        const currentIdx = (((room.currentTurnIndex || 0) % members.length) + members.length) % members.length;
        if (members[currentIdx]?.uid === user.uid) {
          let nextIndex = (currentIdx + 1) % members.length;
          let loopCount = 0;
          while (loopCount < members.length) {
            const nextUser = members[nextIndex];
            const isNextUserCuti = nextUser.uid === user.uid ? true : (nextUser.status === 'cuti');
            if (!isNextUserCuti && nextUser.skipCredits <= 0) break;
            if (!isNextUserCuti && nextUser.skipCredits > 0) {
              await updateDoc(doc(db, 'users', nextUser.uid), { skipCredits: increment(-1) });
            }
            nextIndex = (nextIndex + 1) % members.length;
            loopCount++;
          }
          if (loopCount < members.length) {
            await updateDoc(doc(db, 'rooms', room.id), { currentTurnIndex: nextIndex });
          }
        }
      }
      showToast(newStatus === 'cuti' ? 'Status diubah ke cuti' : 'Status diubah ke aktif');
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setTogglingStatus(false);
    }
  };

  const openImageViewer = (urls: string[]) => {
    if (!urls || urls.length === 0) return;
    setViewingImages(urls);
    setActiveViewIdx(0);
  };

  const onTouchStart = (e: React.TouchEvent) => { touchEnd.current = null; touchStart.current = e.targetTouches[0].clientX; };
  const onTouchMove = (e: React.TouchEvent) => { touchEnd.current = e.targetTouches[0].clientX; };
  const onTouchEnd = () => {
    if (!touchStart.current || !touchEnd.current || !viewingImages) return;
    const distance = touchStart.current - touchEnd.current;
    if (distance > 50) setActiveViewIdx(prev => (prev + 1) % viewingImages.length);
    if (distance < -50) setActiveViewIdx(prev => (prev - 1 + viewingImages.length) % viewingImages.length);
  };

  const safeTurnIndex = members.length > 0
    ? (((room?.currentTurnIndex || 0) % members.length) + members.length) % members.length
    : 0;
  const activeMember = members[safeTurnIndex];
  const isMyTurn = activeMember?.uid === user.uid;
  const currentUserData = members.find(m => m.uid === user.uid);
  const isCurrentInDebt = (activeMember?.bypassDebt || 0) > 0;

  if (loading) {
    return (
      <div className="min-h-[50vh] flex flex-col items-center justify-center gap-3">
        <div className="h-7 w-7 rounded-full border-2 border-slate-200 border-t-blue-600 animate-spin" />
        <p className="text-xs text-slate-500 font-medium">Memuat data kamar...</p>
      </div>
    );
  }

  if (!user.roomId) {
    return (
      <div className="min-h-[60vh] flex items-center justify-center">
        <div className="max-w-sm w-full bg-white border border-slate-200 rounded-xl p-8 text-center space-y-4">
          <div className="mx-auto h-11 w-11 rounded-xl bg-slate-100 text-slate-600 flex items-center justify-center">
            <Clock className="w-5 h-5" />
          </div>
          <div>
            <h1 className="text-lg font-semibold text-slate-900">Menunggu penempatan kamar</h1>
            <p className="text-sm text-slate-500 mt-1">
              Akun Anda sudah terdaftar. Admin akan segera menempatkan Anda ke kamar.
            </p>
          </div>
          <div className="rounded-lg border border-slate-200 bg-slate-50 p-3 text-left text-xs space-y-0.5">
            <p className="font-medium text-slate-900">{user.displayName}</p>
            <p className="text-slate-500">{user.email}</p>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Page header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2.5">
            <h1 className="text-2xl font-semibold text-slate-900 tracking-tight">{room?.name || 'Kamar'}</h1>
            <span className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-600">
              <span className={`h-1.5 w-1.5 rounded-full ${room?.waterStatus === 'empty' ? 'bg-rose-500' : 'bg-emerald-500'}`} />
              {room?.waterStatus === 'empty' ? 'Air habis' : 'Tersedia'}
            </span>
          </div>
          <p className="text-xs text-slate-500 mt-1 tabular-nums">
            Siklus #{room?.cycleCount || 0} &middot; {members.length} penghuni
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <Switch
            checked={currentUserData?.status === 'cuti'}
            onChange={handleToggleStatus}
            label="Mode cuti"
            size="sm"
            disabled={togglingStatus}
          />
          <GlassButton
            size="sm"
            onClick={() => setIsInsightModalOpen(true)}
          >
            Relasi & insight
          </GlassButton>
          {room?.waterStatus !== 'empty' && !activeDelivery && (
            <GlassButton
              size="sm"
              material="tinted"
              className="bg-rose-600 text-white"
              disabled={reportingEmpty}
              onClick={handleReportWaterEmpty}
            >
              {reportingEmpty ? 'Melaporkan...' : 'Lapor air habis'}
            </GlassButton>
          )}
        </div>
      </div>

      {/* Android mobile app notice */}
      <AndroidAppBanner variant="banner" dismissible />

      {/* Stat row */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="bg-white border border-slate-200 rounded-xl p-5">
          <p className="text-xs font-medium text-slate-500">Pengeluaran bulan ini</p>
          <p className="text-2xl font-semibold text-slate-900 mt-1 tabular-nums">Rp {currentMonthSpend.toLocaleString()}</p>
          <p className="text-xs text-slate-500 mt-1 tabular-nums">{currentMonthHistory.length} pembelian</p>
        </div>
        <div className="bg-white border border-slate-200 rounded-xl p-5">
          <p className="text-xs font-medium text-slate-500">Total pengeluaran kamar</p>
          <p className="text-2xl font-semibold text-slate-900 mt-1 tabular-nums">Rp {totalRoomSpend.toLocaleString()}</p>
          <p className="text-xs text-slate-500 mt-1 tabular-nums">{history.length} total pembelian</p>
        </div>
        <div className="bg-white border border-slate-200 rounded-xl p-5">
          <p className="text-xs font-medium text-slate-500">Kuota bypass Anda</p>
          <p className="text-2xl font-semibold text-slate-900 mt-1 tabular-nums">
            {currentUserData?.bypassQuota ?? user.bypassQuota ?? 0} / {currentUserData?.maxBypassQuota ?? 3}
          </p>
          <p className="text-xs text-slate-500 mt-1 tabular-nums">
            Skip point: {currentUserData?.skipCredits || 0} &middot; Utang: {currentUserData?.bypassDebt || 0}
          </p>
        </div>
      </div>

      {/* Water Empty Alert */}
      {room?.waterStatus === 'empty' && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-5 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-start gap-3">
            <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
            <div className="text-sm">
              <p className="font-medium text-rose-900">Air galon di kamar habis</p>
              <p className="text-xs text-rose-700 mt-0.5">
                Dilaporkan oleh {room.waterReportedBy || 'anggota'} ({formatDate(room.waterReportedAt)}). Menunggu {activeMember?.displayName}.
              </p>
            </div>
          </div>
          <GlassButton
            size="sm"
            className="shrink-0"
            onClick={async () => {
              await updateDoc(doc(db, 'rooms', room.id), { waterStatus: 'available', waterReportedBy: null, waterReportedAt: null });
              showToast('Status air diubah ke tersedia');
            }}
          >
            Tandai tersedia
          </GlassButton>
        </div>
      )}

      {/* Active Delivery Banner */}
      {activeDelivery && (
        <div className="bg-white border border-blue-200 rounded-xl p-5 space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div className="flex items-start gap-3">
              <div className="h-9 w-9 rounded-lg bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
                <Truck className="w-4 h-4" />
              </div>
              <div>
                <p className="text-sm font-semibold text-slate-900">
                  {activeDelivery.status === 'delivered'
                    ? `Galon telah diantar oleh ${activeDelivery.tukangGalonName || 'kurir'}`
                    : activeDelivery.status === 'processing'
                    ? `Kurir (${activeDelivery.tukangGalonName}) sedang mengantar`
                    : `Menunggu kurir (${activeDelivery.tukangGalonName})`}
                </p>
                <p className="text-xs text-slate-500 mt-0.5 tabular-nums">
                  Biaya: Rp {(activeDelivery.cost || 0).toLocaleString()}
                </p>
              </div>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              {activeDelivery.photoUrls && activeDelivery.photoUrls.length > 0 && (
                <GlassButton size="sm" onClick={() => openImageViewer(activeDelivery.photoUrls!)}>
                  Bukti beli
                </GlassButton>
              )}
              {activeDelivery.deliveryProofUrls && activeDelivery.deliveryProofUrls.length > 0 && (
                <GlassButton size="sm" material="tinted" className="bg-emerald-600 text-white" onClick={() => openImageViewer(activeDelivery.deliveryProofUrls!)}>
                  Bukti kurir
                </GlassButton>
              )}
              {activeDelivery.status === 'pending' && (
                <GlassButton size="sm" material="tinted" className="bg-rose-600 text-white" onClick={handleCancelDeliveryOrder}>
                  Batalkan
                </GlassButton>
              )}
            </div>
          </div>

          {activeDelivery.status === 'delivered' && (
            <GlassSlideToConfirm
              size="sm"
              pendingLabel="Menyimpan..."
              successLabel="Diterima"
              errorLabel="Gagal, coba lagi"
              fillClassName="bg-emerald-600 text-white"
              onConfirm={handleConfirmDeliveryReceived}
              disabled={confirmingReceipt}
            >
              Geser untuk konfirmasi galon diterima
            </GlassSlideToConfirm>
          )}
        </div>
      )}

      {/* Main grid */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-8 space-y-6">
          {/* Active Turn Card */}
          <div className={`bg-white border rounded-xl p-6 ${isMyTurn ? 'border-blue-300' : 'border-slate-200'}`}>
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div className="flex items-center gap-4 min-w-0">
                <div className="h-14 w-14 rounded-full bg-slate-100 border border-slate-200 overflow-hidden flex items-center justify-center shrink-0 text-lg font-semibold text-slate-600">
                  {activeMember?.photoUrl ? (
                    <img src={activeMember.photoUrl} alt={activeMember.displayName} className="w-full h-full object-cover" />
                  ) : (
                    activeMember?.displayName?.charAt(0) || '?'
                  )}
                </div>
                <div className="min-w-0">
                  <p className="text-xs font-medium text-slate-500">Penanggung jawab giliran saat ini</p>
                  <div className="flex items-center gap-2 mt-0.5">
                    <h2 className="text-xl font-semibold text-slate-900 truncate">{activeMember?.displayName || '-'}</h2>
                    {isMyTurn && (
                      <span className="text-xs font-medium text-blue-600 bg-blue-50 border border-blue-200 rounded-md px-2 py-0.5">
                        Giliran Anda
                      </span>
                    )}
                  </div>
                  {isCurrentInDebt && (
                    <p className="text-xs text-rose-600 font-medium mt-1">
                      Sedang melunasi utang ({activeMember?.bypassDebt} galon)
                    </p>
                  )}
                </div>
              </div>

              {isMyTurn && !activeDelivery && (currentUserData?.bypassQuota || 0) > 0 && !room?.lastBypasserUid && !isCurrentInDebt && (
                <GlassButton
                  size="sm"
                  icon={<Repeat />}
                  iconPosition="start"
                  className="shrink-0"
                  onClick={() => setIsBypassModalOpen(true)}
                >
                  Gunakan bypass
                </GlassButton>
              )}
            </div>

            {isMyTurn && !activeDelivery && (
              <div className="mt-6 pt-5 border-t border-slate-100 flex flex-col sm:flex-row sm:items-end gap-3">
                <div className="flex-1">
                  <label className="text-xs font-medium text-slate-700 mb-1.5 block">Biaya galon hari ini (Rp)</label>
                  <GlassInput
                    size="md"
                    type="number"
                    start={<span className="text-xs font-semibold">Rp</span>}
                    value={String(purchaseCost)}
                    onValueChange={(next) => setPurchaseCost(Number(next) || 0)}
                    clearable={false}
                    className="w-full"
                    inputClassName="tabular-nums"
                  />
                </div>
                <GlassButton
                  size="md"
                  material="tinted"
                  className="bg-blue-600 text-white shrink-0"
                  onClick={() => {
                    setIsMethodModalOpen(true);
                    setSelectedPhotos([]);
                    setSelectedTukang(null);
                    setIsDeliveryEnabled(false);
                  }}
                >
                  Konfirmasi giliran
                </GlassButton>
              </div>
            )}
          </div>

          {/* Current Month Purchases Table */}
          <div className="bg-white border border-slate-200 rounded-xl overflow-clip">
            <div className="px-5 py-4 border-b border-slate-100 flex items-center justify-between">
              <h2 className="text-sm font-semibold text-slate-900">Riwayat pembelian bulan ini</h2>
              <GlassButton
                size="sm"
                onClick={() => setIsStatsModalOpen(true)}
              >
                Lihat arsip
              </GlassButton>
            </div>
            <div className="overflow-x-auto custom-scrollbar">
              <table className="w-full text-left border-collapse min-w-[520px]">
                <thead>
                  <tr className="bg-slate-50 border-b border-slate-200 text-xs font-medium text-slate-500">
                    <th className="py-2.5 px-4">Waktu</th>
                    <th className="py-2.5 px-4">Pembeli</th>
                    <th className="py-2.5 px-4">Catatan</th>
                    <th className="py-2.5 px-4 text-right">Biaya</th>
                    <th className="py-2.5 px-4 text-right">Bukti</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 text-sm">
                  {currentMonthHistory.length === 0 ? (
                    <tr>
                      <td colSpan={5} className="py-10 text-center text-xs text-slate-400">Belum ada pembelian bulan ini</td>
                    </tr>
                  ) : (
                    currentMonthHistory.map(h => (
                      <tr key={h.id} className="hover:bg-slate-50 transition-colors">
                        <td className="py-3 px-4 text-xs text-slate-500 whitespace-nowrap tabular-nums">{formatDate(h.timestamp)}</td>
                        <td className="py-3 px-4">
                          <span className="font-medium text-slate-900">{h.buyerName}</span>
                          {h.isDebtPayment && <span className="ml-2 text-[11px] font-medium text-rose-600">Pelunasan</span>}
                        </td>
                        <td className="py-3 px-4 text-xs text-slate-600 max-w-[180px] truncate">{h.description || '-'}</td>
                        <td className="py-3 px-4 text-right font-medium text-slate-900 tabular-nums whitespace-nowrap">
                          Rp {(h.cost || 0).toLocaleString()}
                        </td>
                        <td className="py-3 px-4 text-right">
                          {h.photoUrls && h.photoUrls.length > 0 && (
                            <button
                              type="button"
                              onClick={() => openImageViewer(h.photoUrls)}
                              aria-label="Lihat bukti"
                              className="inline-flex h-7 w-7 items-center justify-center rounded-md border border-slate-200 text-slate-600 hover:bg-slate-100 cursor-pointer"
                            >
                              <ImageIcon className="w-3.5 h-3.5" />
                            </button>
                          )}
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>

        {/* Right column: Queue */}
        <div className="lg:col-span-4">
          <div className="bg-white border border-slate-200 rounded-xl overflow-hidden lg:sticky lg:top-20">
            <div className="px-4 py-3.5 border-b border-slate-100 flex items-center justify-between">
              <h2 className="text-sm font-semibold text-slate-900">Antrean giliran</h2>
              <span className="text-xs text-slate-500 tabular-nums">{members.length} orang</span>
            </div>
            <div className="divide-y divide-slate-100">
              {members.map((m, i) => {
                const isActive = i === safeTurnIndex;
                const isCuti = m.status === 'cuti';
                const isSelf = m.uid === user.uid;
                return (
                  <div key={m.uid} className={`px-4 py-3 flex items-center justify-between gap-2 ${isActive ? 'bg-blue-50/60' : ''}`}>
                    <div className="flex items-center gap-3 min-w-0">
                      <span className="text-xs text-slate-400 tabular-nums w-4 shrink-0">{i + 1}</span>
                      <div className="min-w-0">
                        <p className={`text-sm font-medium truncate ${isCuti ? 'line-through text-slate-400' : 'text-slate-900'}`}>
                          {m.displayName} {isSelf && <span className="text-xs font-normal text-slate-500">(Anda)</span>}
                        </p>
                        <p className="text-[11px] text-slate-500 tabular-nums">
                          Bypass {m.bypassQuota ?? 0}
                          {(m.skipCredits || 0) > 0 ? ` · Skip +${m.skipCredits}` : ''}
                          {(m.bypassDebt || 0) > 0 ? ` · Utang ${m.bypassDebt}` : ''}
                        </p>
                      </div>
                    </div>
                    {isCuti ? (
                      <span className="text-[11px] font-medium text-amber-700">Cuti</span>
                    ) : isActive ? (
                      <span className="text-[11px] font-medium text-blue-600">Aktif</span>
                    ) : null}
                  </div>
                );
              })}
            </div>
          </div>
        </div>
      </div>

      {/* Insight Modal */}
      <Modal isOpen={isInsightModalOpen} onClose={() => setIsInsightModalOpen(false)} title="Relasi & insight kamar" maxWidth="max-w-lg">
        <div className="space-y-5">
          <div className="flex justify-center">
            <GlassTabs
              aria-label="Tab insight"
              value={insightTab}
              onValueChange={(v) => setInsightTab(v as 'helping' | 'borrowing')}
              options={[
                { value: 'helping', label: 'Membantu' },
                { value: 'borrowing', label: 'Dibantu' }
              ]}
            />
          </div>

          <div className="grid grid-cols-3 gap-3 text-center">
            <div className="rounded-lg border border-slate-200 p-3">
              <p className="text-[11px] text-slate-500">Top pembeli</p>
              <p className="text-xs font-semibold text-slate-900 truncate mt-0.5">{stats.topBuyer?.[0] || '-'}</p>
            </div>
            <div className="rounded-lg border border-slate-200 p-3">
              <p className="text-[11px] text-slate-500">Paling membantu</p>
              <p className="text-xs font-semibold text-slate-900 truncate mt-0.5">{stats.topHelper?.[0] || '-'}</p>
            </div>
            <div className="rounded-lg border border-slate-200 p-3">
              <p className="text-[11px] text-slate-500">Sering dibantu</p>
              <p className="text-xs font-semibold text-slate-900 truncate mt-0.5">{stats.mostHelped?.[0] || '-'}</p>
            </div>
          </div>

          {insightTab === 'helping' ? (
            <div className="border border-slate-200 rounded-xl divide-y divide-slate-100">
              {Object.entries(currentUserData?.helpedBy || {}).length === 0 ? (
                <p className="text-center text-xs text-slate-400 py-8">Belum ada catatan membantu anggota lain.</p>
              ) : (
                Object.entries(currentUserData?.helpedBy || {}).map(([uid, info]: [string, any]) => (
                  <div key={uid} className="p-3.5 flex items-center justify-between gap-3">
                    <div>
                      <p className="text-sm font-medium text-slate-900">{info.name}</p>
                      <p className="text-xs text-slate-500">Dibantu {info.count}x</p>
                    </div>
                    {(currentUserData?.skipCredits || 0) > 0 && (
                      <GlassButton
                        size="sm"
                        material="tinted"
                        className="bg-emerald-600 text-white shrink-0"
                        onClick={() => handleSettleCash(uid, info.name)}
                      >
                        Lunas tunai
                      </GlassButton>
                    )}
                  </div>
                ))
              )}
            </div>
          ) : (
            <div className="border border-slate-200 rounded-xl divide-y divide-slate-100">
              {Object.entries(currentUserData?.borrowedFrom || {}).length === 0 ? (
                <p className="text-center text-xs text-slate-400 py-8">Tidak ada riwayat meminjam giliran.</p>
              ) : (
                Object.entries(currentUserData?.borrowedFrom || {}).map(([uid, info]: [string, any]) => (
                  <div key={uid} className="p-3.5 flex items-center justify-between gap-3">
                    <div>
                      <p className="text-sm font-medium text-slate-900">{info.name}</p>
                      <p className="text-xs text-slate-500">Meminjam {info.count}x</p>
                    </div>
                  </div>
                ))
              )}
            </div>
          )}
        </div>
      </Modal>

      {/* Archive Modal */}
      <Modal isOpen={isStatsModalOpen} onClose={() => setIsStatsModalOpen(false)} title="Arsip pembelian kamar" maxWidth="max-w-2xl">
        <div className="border border-slate-200 rounded-xl overflow-hidden">
          <table className="w-full text-left border-collapse text-sm">
            <thead>
              <tr className="bg-slate-50 border-b border-slate-200 text-xs font-medium text-slate-500">
                <th className="py-2.5 px-4">Waktu</th>
                <th className="py-2.5 px-4">Pembeli</th>
                <th className="py-2.5 px-4 text-right">Biaya</th>
                <th className="py-2.5 px-4 text-right">Bukti</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {history.length === 0 ? (
                <tr><td colSpan={4} className="py-8 text-center text-xs text-slate-400">Belum ada riwayat pembelian</td></tr>
              ) : (
                history.map(h => (
                  <tr key={h.id} className="hover:bg-slate-50">
                    <td className="py-2.5 px-4 text-xs text-slate-500 tabular-nums">{formatDate(h.timestamp, true)}</td>
                    <td className="py-2.5 px-4 font-medium text-slate-900">{h.buyerName}</td>
                    <td className="py-2.5 px-4 text-right font-medium text-slate-900 tabular-nums">Rp {(h.cost || 0).toLocaleString()}</td>
                    <td className="py-2.5 px-4 text-right">
                      {h.photoUrls && h.photoUrls.length > 0 && (
                        <button type="button" onClick={() => openImageViewer(h.photoUrls)} className="text-xs font-medium text-blue-600 hover:underline cursor-pointer">
                          Lihat
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </Modal>

      {/* Confirm Purchase Modal */}
      <Modal isOpen={isMethodModalOpen} onClose={() => setIsMethodModalOpen(false)} title="Konfirmasi pembelian galon" maxWidth="max-w-2xl">
        <div className="space-y-5">
          <div className="space-y-2">
            <p className="text-xs font-medium text-slate-700">Jenis galon</p>
            <div className="overflow-x-auto sm:overflow-visible no-scrollbar py-5 -my-5 px-3 -mx-3">
              <GlassTabs
                aria-label="Jenis galon"
                value={gallonType}
                onValueChange={(v) => {
                  setGallonType(v);
                  if (v === 'isi_ulang') setPurchaseCost(6000);
                  else if (v === 'aqua') setPurchaseCost(20000);
                  else if (v === 'le_minerale') setPurchaseCost(21000);
                }}
                options={[
                  { value: 'isi_ulang', label: 'Isi ulang' },
                  { value: 'aqua', label: 'Aqua' },
                  { value: 'le_minerale', label: 'Le Minerale' },
                  { value: 'kustom', label: 'Lainnya' }
                ]}
              />
            </div>
          </div>

          <div className="space-y-2">
            <label className="text-xs font-medium text-slate-700 block">Biaya galon (Rp)</label>
            <GlassInput
              size="md"
              type="number"
              start={<span className="text-xs font-semibold">Rp</span>}
              value={String(purchaseCost)}
              onValueChange={(next) => setPurchaseCost(Number(next) || 0)}
              clearable={false}
              className="w-full"
              inputClassName="tabular-nums"
            />
          </div>

          <div className="space-y-2">
            <p className="text-xs font-medium text-slate-700">Sumber dana</p>
            <GlassTabs
              aria-label="Sumber dana"
              value={paymentMethod}
              onValueChange={(v) => setPaymentMethod(v as 'pribadi' | 'kas')}
              options={[
                { value: 'pribadi', label: 'Uang pribadi' },
                { value: 'kas', label: 'Kas kamar' }
              ]}
            />
          </div>

          <div className="space-y-2">
            <p className="text-xs font-medium text-slate-700">Bukti foto (wajib)</p>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <label className="h-32 rounded-xl border border-dashed border-slate-300 bg-slate-50 hover:bg-slate-100 flex flex-col items-center justify-center cursor-pointer transition-colors">
                <input type="file" multiple className="hidden" accept="image/*" onChange={handleFileChange} />
                <Camera className="w-5 h-5 text-slate-500 mb-1.5" />
                <span className="text-xs font-medium text-slate-700">{isCompressing ? 'Mengompres...' : 'Pilih atau ambil foto'}</span>
              </label>

              <div className="h-32 rounded-xl border border-slate-200 bg-white p-2.5 overflow-y-auto custom-scrollbar">
                {selectedPhotos.length === 0 ? (
                  <div className="h-full flex items-center justify-center text-xs text-slate-400">Preview foto</div>
                ) : (
                  <div className="grid grid-cols-3 gap-2">
                    {selectedPhotos.map((photo, idx) => (
                      <div key={idx} className="relative aspect-square rounded-lg overflow-hidden border border-slate-200">
                        <img src={photo} alt={`Bukti ${idx + 1}`} className="w-full h-full object-cover" />
                        <button
                          type="button"
                          onClick={() => removePhoto(idx)}
                          aria-label="Hapus foto"
                          className="absolute top-1 right-1 h-5 w-5 rounded bg-rose-600 text-white flex items-center justify-center cursor-pointer"
                        >
                          <Trash2 className="w-3 h-3" />
                        </button>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </div>

          <div>
            <label className="text-xs font-medium text-slate-700 mb-1.5 block">Catatan tambahan (opsional)</label>
            <GlassInput
              size="md"
              value={description}
              onValueChange={(next) => setDescription(next)}
              placeholder="Contoh: bayar pakai QRIS"
              clearable
              clearLabel="Hapus catatan"
              className="w-full"
            />
          </div>

          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <p className="text-xs font-medium text-slate-700">Gunakan jasa kurir</p>
              <Switch
                checked={isDeliveryEnabled}
                onChange={(checked) => {
                  setIsDeliveryEnabled(checked);
                  if (!checked) setSelectedTukang(null);
                }}
                label="Pakai kurir"
                size="sm"
              />
            </div>

            {isDeliveryEnabled && (
              availableTukang.length === 0 ? (
                <p className="py-5 text-center text-xs text-slate-400 border border-dashed border-slate-200 rounded-lg">
                  Tidak ada kurir sedang online
                </p>
              ) : (
                <AnimatedSelect
                  label="Pilih kurir"
                  value={selectedTukang?.uid || ''}
                  onChange={(uid) => {
                    if (uid === 'broadcast') {
                      setSelectedTukang({ uid: 'broadcast', displayName: 'Siapa Saja' } as any);
                    } else {
                      setSelectedTukang(availableTukang.find(t => t.uid === uid) || null);
                    }
                  }}
                  options={[
                    ...availableTukang.map(tukang => ({ value: tukang.uid, label: `${tukang.displayName} (Online)` })),
                    { value: 'broadcast', label: 'Siapa Saja (Broadcast)' }
                  ]}
                  placeholder="Pilih kurir yang sedang online..."
                  search="Cari kurir..."
                  empty="Kurir tidak ditemukan"
                  className="w-full"
                />
              )
            )}
          </div>

          <div className="pt-4 border-t border-slate-100 flex justify-end gap-2">
            <GlassButton
              size="md"
              onClick={() => setIsMethodModalOpen(false)}
            >
              Batal
            </GlassButton>
            <GlassActionButton
              size="md"
              material="tinted"
              className="bg-blue-600 text-white"
              pendingLabel="Menyimpan..."
              successLabel="Tersimpan"
              errorLabel="Gagal"
              disabled={uploading || isCompressing || selectedPhotos.length === 0 || (isDeliveryEnabled && !selectedTukang)}
              onAction={handleFinalSubmit}
            >
              Simpan giliran
            </GlassActionButton>
          </div>
        </div>
      </Modal>

      {/* Bypass Modal */}
      <Modal isOpen={isBypassModalOpen} onClose={() => setIsBypassModalOpen(false)} title="Bypass giliran">
        <div className="space-y-4">
          <p className="text-sm text-slate-600">
            Pilih teman sekamar yang menggantikan giliran hari ini. Pengganti mendapat +1 skip point dan Anda mencatat 1 utang galon.
          </p>
          <div className="border border-slate-200 rounded-xl divide-y divide-slate-100">
            {members.filter(m => m.uid !== user.uid).map(m => (
              <button
                key={m.uid}
                type="button"
                disabled={bypassing}
                onClick={() => handleBypassTurn(m.uid)}
                className="w-full px-4 py-3 flex items-center justify-between text-left hover:bg-slate-50 cursor-pointer disabled:opacity-50"
              >
                <span className="text-sm font-medium text-slate-900">{m.displayName}</span>
                <span className="text-xs font-medium text-blue-600">Pilih</span>
              </button>
            ))}
          </div>
        </div>
      </Modal>

      {/* Image Viewer Modal */}
      <Modal isOpen={viewingImages !== null} onClose={() => { setViewingImages(null); setActiveViewIdx(0); }} title="Bukti foto" maxWidth="max-w-3xl">
        {viewingImages && viewingImages.length > 0 && (
          <div className="space-y-4">
            <div
              className="relative overflow-hidden rounded-xl border border-slate-200 bg-slate-50"
              onTouchStart={onTouchStart}
              onTouchMove={onTouchMove}
              onTouchEnd={onTouchEnd}
            >
              <div className="flex transition-transform duration-300" style={{ transform: `translateX(-${activeViewIdx * 100}%)` }}>
                {viewingImages.map((img, idx) => (
                  <div key={idx} className="min-w-full flex justify-center items-center p-4">
                    <img src={img} alt={`Bukti ${idx + 1}`} className="max-w-full max-h-[60vh] object-contain rounded-lg" />
                  </div>
                ))}
              </div>
              {viewingImages.length > 1 && (
                <>
                  <button type="button" aria-label="Sebelumnya" onClick={() => setActiveViewIdx((activeViewIdx - 1 + viewingImages.length) % viewingImages.length)} className="absolute left-3 top-1/2 -translate-y-1/2 h-9 w-9 rounded-full bg-white border border-slate-200 shadow-sm text-slate-700 flex items-center justify-center cursor-pointer">
                    <ChevronLeft className="w-4 h-4" />
                  </button>
                  <button type="button" aria-label="Selanjutnya" onClick={() => setActiveViewIdx((activeViewIdx + 1) % viewingImages.length)} className="absolute right-3 top-1/2 -translate-y-1/2 h-9 w-9 rounded-full bg-white border border-slate-200 shadow-sm text-slate-700 flex items-center justify-center cursor-pointer">
                    <ChevronRight className="w-4 h-4" />
                  </button>
                </>
              )}
            </div>
            <div className="flex items-center justify-between">
              <span className="text-xs text-slate-500 tabular-nums">Foto {activeViewIdx + 1} dari {viewingImages.length}</span>
              <GlassButton size="sm" onClick={() => { setViewingImages(null); setActiveViewIdx(0); }}>
                Tutup
              </GlassButton>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
};

export default StudentDashboard;
