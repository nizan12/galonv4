import React, { useState, useEffect, useMemo, useRef } from 'react';
import { db } from '../firebase';
import { collection, onSnapshot, query, orderBy, doc, updateDoc, serverTimestamp, getDoc } from 'firebase/firestore';
import { UserProfile, DeliveryOrder } from '../types';
import { useToast } from '../context/ToastContext';
import Modal from '../components/Modal';
import { sendWA } from '../utils/whatsapp';
import {
  GlassButton,
  GlassActionButton,
  GlassTabs,
  GlassSlideToConfirm
} from '@/components/liquid-glass';
import { Switch } from '@/components/liquid-glass/controls/Switch';
import {
  Camera,
  ChevronLeft,
  ChevronRight,
  MessageCircle,
  Trash2
} from 'lucide-react';

interface TukangGalonDashboardProps {
  user: UserProfile;
}

const TukangGalonDashboard: React.FC<TukangGalonDashboardProps> = ({ user }) => {
  const { showToast } = useToast();
  const [orders, setOrders] = useState<DeliveryOrder[]>([]);
  const [buyerPhones, setBuyerPhones] = useState<{ [uid: string]: string }>({});
  const [isOnline, setIsOnline] = useState(user.isOnline || false);
  const [loading, setLoading] = useState(true);
  const [activeTab, setActiveTab] = useState<'incoming' | 'processing' | 'completed'>('incoming');

  const [viewingImages, setViewingImages] = useState<string[] | null>(null);
  const [activeViewIdx, setActiveViewIdx] = useState(0);

  const [confirmingOrder, setConfirmingOrder] = useState<DeliveryOrder | null>(null);
  const [completingOrder, setCompletingOrder] = useState<DeliveryOrder | null>(null);
  const [deliveryPhotos, setDeliveryPhotos] = useState<string[]>([]);
  const [isActionLoading, setIsActionLoading] = useState(false);
  const [isCompressing, setIsCompressing] = useState(false);

  const touchStart = useRef<number | null>(null);
  const touchEnd = useRef<number | null>(null);

  useEffect(() => {
    const qOrders = query(collection(db, 'delivery_orders'), orderBy('timestamp', 'desc'));
    const unsubOrders = onSnapshot(qOrders, (snapshot) => {
      setOrders(snapshot.docs.map(d => ({ ...d.data(), id: d.id } as DeliveryOrder)));
      setLoading(false);
    });
    return () => unsubOrders();
  }, []);

  useEffect(() => {
    const fetchMissingPhones = async () => {
      const uniqueBuyerUids: string[] = Array.from(new Set(orders.map(o => o.buyerUid)));
      const newPhones: { [uid: string]: string } = { ...buyerPhones };
      let updated = false;
      for (const uid of uniqueBuyerUids) {
        if (!newPhones[uid]) {
          const userDoc = await getDoc(doc(db, 'users', uid));
          if (userDoc.exists()) {
            newPhones[uid] = userDoc.data().phoneNumber || '';
            updated = true;
          }
        }
      }
      if (updated) setBuyerPhones(newPhones);
    };
    if (orders.length > 0) fetchMissingPhones();
  }, [orders]);

  const toggleOnline = async (newStatus: boolean) => {
    setIsOnline(newStatus);
    try {
      await updateDoc(doc(db, 'users', user.uid), { isOnline: newStatus });
      showToast(newStatus ? 'Status online aktif' : 'Status diubah ke offline');
    } catch (err: any) {
      showToast(err.message, 'error');
    }
  };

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

  const handleDeliveryFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = e.target.files;
    if (!files || files.length === 0) return;
    setIsCompressing(true);
    try {
      const newPhotos: string[] = [];
      for (let i = 0; i < files.length; i++) newPhotos.push(await compressImage(files[i]));
      setDeliveryPhotos(prev => [...prev, ...newPhotos]);
    } catch (err: any) {
      showToast('Gagal memproses foto: ' + err.message, 'error');
    } finally {
      setIsCompressing(false);
    }
  };

  const removeDeliveryPhoto = (index: number) => {
    setDeliveryPhotos(prev => prev.filter((_, i) => i !== index));
  };

  const handleUpdateOrderStatus = async (orderId: string, newStatus: DeliveryOrder['status'], extraData: any = {}) => {
    setIsActionLoading(true);
    try {
      const order = orders.find(o => o.id === orderId);
      const studentPhone = order ? buyerPhones[order.buyerUid] : null;
      const updateData: any = { status: newStatus, ...extraData };

      if (newStatus === 'delivered' || newStatus === 'processing') {
        updateData.tukangGalonUid = user.uid;
        updateData.tukangGalonName = user.displayName;
      }
      if (newStatus === 'delivered') updateData.deliveredAt = serverTimestamp();

      await updateDoc(doc(db, 'delivery_orders', orderId), updateData);

      if (newStatus === 'delivered') {
        const pId = order?.purchaseId || completingOrder?.purchaseId;
        if (pId) {
          await updateDoc(doc(db, 'purchases', pId), { deliveryProofUrls: extraData.deliveryProofUrls || [] });
        }
        if (order?.roomId) {
          await updateDoc(doc(db, 'rooms', order.roomId), {
            waterStatus: 'available',
            waterReportedBy: null,
            waterReportedAt: null
          });
        }
      }

      if (studentPhone) {
        let waMessage = '';
        if (newStatus === 'processing') {
          waMessage = `*PESANAN SEDANG DIPROSES*\n---\nHalo *${order?.buyerName}*, pesanan galon untuk *${order?.roomName}* sedang diantar oleh *${user.displayName}*.`;
        } else if (newStatus === 'delivered') {
          waMessage = `*GALON SUDAH SAMPAI*\n---\nHalo *${order?.buyerName}*, galon untuk *${order?.roomName}* sudah sampai oleh *${user.displayName}*. Bukti pengantaran sudah diunggah.`;
        } else if (newStatus === 'cancelled') {
          waMessage = `*PESANAN DIBATALKAN*\n---\nHalo *${order?.buyerName}*, pesanan galon untuk *${order?.roomName}* dibatalkan (${extraData.cancelReason || 'Stok habis'}).`;
        }
        if (waMessage) await sendWA(studentPhone, waMessage);
      }

      showToast(
        newStatus === 'delivered' ? 'Pesanan ditandai sampai' : newStatus === 'processing' ? 'Pesanan diproses' : 'Pesanan dibatalkan'
      );
      setConfirmingOrder(null);
      setCompletingOrder(null);
      setDeliveryPhotos([]);
    } catch (err: any) {
      showToast(err.message, 'error');
      throw err;
    } finally {
      setIsActionLoading(false);
    }
  };

  const openWA = (phone: string, roomName: string) => {
    if (!phone) {
      showToast('Nomor WhatsApp pemesan tidak tersedia', 'error');
      return;
    }
    let cleaned = phone.replace(/\D/g, '');
    if (cleaned.startsWith('0')) cleaned = '62' + cleaned.slice(1);
    else if (!cleaned.startsWith('62')) cleaned = '62' + cleaned;
    window.open(`https://wa.me/${cleaned}?text=${encodeURIComponent(`Halo, saya ${user.displayName} (kurir galon) untuk pesanan ${roomName}.`)}`, '_blank');
  };

  const formatDate = (ts: any) => {
    if (!ts) return 'Baru saja';
    const date = ts.toDate ? ts.toDate() : new Date(ts.seconds * 1000);
    return date.toLocaleString('id-ID', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });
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

  const incomingOrders = useMemo(
    () => orders.filter(o => o.status === 'pending' && (o.tukangGalonUid === user.uid || o.tukangGalonUid === null)),
    [orders, user.uid]
  );
  const processingOrders = useMemo(
    () => orders.filter(o => o.status === 'processing' && o.tukangGalonUid === user.uid),
    [orders, user.uid]
  );
  const allCompletedOrders = useMemo(
    () => orders.filter(o => (o.status === 'delivered' || o.status === 'completed') && o.tukangGalonUid === user.uid),
    [orders, user.uid]
  );

  const stats = useMemo(() => {
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    const todayOrders = allCompletedOrders.filter(o => (o.deliveredAt?.toDate ? o.deliveredAt.toDate() : new Date()) >= today);
    return {
      todayCount: todayOrders.length,
      todayEarnings: todayOrders.reduce((acc, o) => acc + (o.cost || 0), 0),
      totalCount: allCompletedOrders.length
    };
  }, [allCompletedOrders]);

  const currentList = activeTab === 'incoming' ? incomingOrders : activeTab === 'processing' ? processingOrders : allCompletedOrders;

  if (loading) {
    return (
      <div className="min-h-[50vh] flex flex-col items-center justify-center gap-3">
        <div className="h-7 w-7 rounded-full border-2 border-slate-200 border-t-blue-600 animate-spin" />
        <p className="text-xs text-slate-500 font-medium">Memuat pesanan...</p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold text-slate-900 tracking-tight">Portal kurir</h1>
          <p className="text-xs text-slate-500 mt-1">Kelola pesanan dan pengantaran galon asrama</p>
        </div>
        <Switch
          checked={isOnline}
          onChange={toggleOnline}
          label={isOnline ? 'Online' : 'Offline'}
          size="sm"
        />
      </div>

      {/* Stat row */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-white border border-slate-200 rounded-xl p-5">
          <p className="text-xs font-medium text-slate-500">Pesanan masuk</p>
          <p className="text-2xl font-semibold text-slate-900 mt-1 tabular-nums">{incomingOrders.length}</p>
        </div>
        <div className="bg-white border border-slate-200 rounded-xl p-5">
          <p className="text-xs font-medium text-slate-500">Sedang diantar</p>
          <p className="text-2xl font-semibold text-slate-900 mt-1 tabular-nums">{processingOrders.length}</p>
        </div>
        <div className="bg-white border border-slate-200 rounded-xl p-5">
          <p className="text-xs font-medium text-slate-500">Terantar hari ini</p>
          <p className="text-2xl font-semibold text-slate-900 mt-1 tabular-nums">{stats.todayCount}</p>
        </div>
        <div className="bg-white border border-slate-200 rounded-xl p-5">
          <p className="text-xs font-medium text-slate-500">Nilai hari ini</p>
          <p className="text-2xl font-semibold text-slate-900 mt-1 tabular-nums">Rp {stats.todayEarnings.toLocaleString()}</p>
        </div>
      </div>

      {/* Orders Data Table */}
      <div className="bg-white border border-slate-200 rounded-xl overflow-hidden">
        <div className="p-4 border-b border-slate-100 flex items-center justify-between gap-4 overflow-x-auto no-scrollbar">
          <GlassTabs
            aria-label="Filter pesanan"
            value={activeTab}
            onValueChange={(v) => setActiveTab(v as 'incoming' | 'processing' | 'completed')}
            size="sm"
            options={[
              { value: 'incoming', label: `Masuk (${incomingOrders.length})` },
              { value: 'processing', label: `Diantar (${processingOrders.length})` },
              { value: 'completed', label: `Riwayat (${allCompletedOrders.length})` }
            ]}
          />
        </div>

        <div className="overflow-x-auto custom-scrollbar">
          <table className="w-full text-left border-collapse min-w-[740px]">
            <thead>
              <tr className="bg-slate-50 border-b border-slate-200 text-xs font-medium text-slate-500">
                <th className="py-2.5 px-4">Waktu</th>
                <th className="py-2.5 px-4">Kamar</th>
                <th className="py-2.5 px-4">Pemesan</th>
                <th className="py-2.5 px-4">Catatan</th>
                <th className="py-2.5 px-4 text-right">Biaya</th>
                <th className="py-2.5 px-4">Bukti</th>
                <th className="py-2.5 px-4 text-right">Aksi</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-sm">
              {currentList.length === 0 ? (
                <tr>
                  <td colSpan={7} className="py-12 text-center text-xs text-slate-400">
                    Tidak ada pesanan pada tab ini
                  </td>
                </tr>
              ) : (
                currentList.map(order => (
                  <tr key={order.id} className="hover:bg-slate-50 transition-colors">
                    <td className="py-3 px-4 text-xs text-slate-500 whitespace-nowrap tabular-nums">
                      {formatDate(order.deliveredAt || order.timestamp)}
                    </td>
                    <td className="py-3 px-4 font-medium text-slate-900">{order.roomName}</td>
                    <td className="py-3 px-4 text-slate-700">{order.buyerName}</td>
                    <td className="py-3 px-4 text-xs text-slate-600 max-w-[180px] truncate">{order.description || '-'}</td>
                    <td className="py-3 px-4 text-right font-medium text-slate-900 tabular-nums whitespace-nowrap">
                      Rp {(order.cost || 0).toLocaleString()}
                    </td>
                    <td className="py-3 px-4">
                      <div className="inline-flex items-center gap-1.5">
                        {order.photoUrls && order.photoUrls.length > 0 && (
                          <button type="button" onClick={() => openImageViewer(order.photoUrls!)} className="px-2 py-0.5 rounded border border-slate-200 text-xs text-slate-600 hover:bg-slate-100 cursor-pointer">
                            Beli
                          </button>
                        )}
                        {order.deliveryProofUrls && order.deliveryProofUrls.length > 0 && (
                          <button type="button" onClick={() => openImageViewer(order.deliveryProofUrls!)} className="px-2 py-0.5 rounded border border-emerald-200 bg-emerald-50 text-xs text-emerald-700 hover:bg-emerald-100 cursor-pointer">
                            Kurir
                          </button>
                        )}
                      </div>
                    </td>
                    <td className="py-3 px-4 text-right">
                      <div className="inline-flex items-center gap-1.5">
                        {buyerPhones[order.buyerUid] && activeTab !== 'completed' && (
                          <button
                            type="button"
                            aria-label="WhatsApp pemesan"
                            onClick={() => openWA(buyerPhones[order.buyerUid], order.roomName)}
                            className="h-7 w-7 rounded-md border border-emerald-200 bg-emerald-50 hover:bg-emerald-100 text-emerald-700 flex items-center justify-center cursor-pointer"
                          >
                            <MessageCircle className="w-3.5 h-3.5" />
                          </button>
                        )}
                        {activeTab === 'incoming' && (
                          <>
                            <button
                              type="button"
                              onClick={() => setConfirmingOrder(order)}
                              className="px-2.5 py-1 rounded-md bg-blue-600 hover:bg-blue-700 text-white text-xs font-medium cursor-pointer"
                            >
                              Terima
                            </button>
                            <button
                              type="button"
                              onClick={() => {
                                if (confirm('Tolak pesanan ini?')) {
                                  handleUpdateOrderStatus(order.id, 'cancelled', { cancelReason: 'Ditolak kurir' });
                                }
                              }}
                              className="px-2.5 py-1 rounded-md border border-rose-200 bg-rose-50 hover:bg-rose-100 text-rose-700 text-xs font-medium cursor-pointer"
                            >
                              Tolak
                            </button>
                          </>
                        )}
                        {activeTab === 'processing' && (
                          <button
                            type="button"
                            onClick={() => { setCompletingOrder(order); setDeliveryPhotos([]); }}
                            className="px-2.5 py-1 rounded-md bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-medium cursor-pointer"
                          >
                            Selesaikan
                          </button>
                        )}
                        {activeTab === 'completed' && (
                          <span className="text-xs font-medium text-emerald-700">
                            {order.status === 'completed' ? 'Diterima' : 'Sampai'}
                          </span>
                        )}
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Confirm Order Modal */}
      <Modal isOpen={confirmingOrder !== null} onClose={() => setConfirmingOrder(null)} title="Terima pesanan">
        {confirmingOrder && (
          <div className="space-y-5">
            <p className="text-sm text-slate-600">
              Terima pengantaran untuk <strong className="text-slate-900">{confirmingOrder.roomName}</strong> ({confirmingOrder.buyerName}) senilai{' '}
              <strong className="text-slate-900 tabular-nums">Rp {(confirmingOrder.cost || 0).toLocaleString()}</strong>?
            </p>
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setConfirmingOrder(null)} className="px-4 py-2 rounded-lg border border-slate-200 text-sm font-medium text-slate-700 hover:bg-slate-50 cursor-pointer">
                Batal
              </button>
              <GlassActionButton
                size="md"
                material="tinted"
                className="bg-blue-600 text-white"
                pendingLabel="Memproses..."
                successLabel="Diterima"
                onAction={() => handleUpdateOrderStatus(confirmingOrder.id, 'processing')}
              >
                Terima & antar
              </GlassActionButton>
            </div>
          </div>
        )}
      </Modal>

      {/* Complete Order Modal */}
      <Modal isOpen={completingOrder !== null} onClose={() => setCompletingOrder(null)} title="Selesaikan pengantaran">
        {completingOrder && (
          <div className="space-y-5">
            <div className="rounded-lg border border-slate-200 bg-slate-50 px-4 py-3 text-sm">
              <p className="font-medium text-slate-900">{completingOrder.roomName}</p>
              <p className="text-xs text-slate-500">Pemesan: {completingOrder.buyerName}</p>
            </div>

            <div className="space-y-2">
              <p className="text-xs font-medium text-slate-700">Foto bukti pengantaran (wajib)</p>
              <label className="h-28 rounded-xl border border-dashed border-slate-300 bg-slate-50 hover:bg-slate-100 flex flex-col items-center justify-center cursor-pointer transition-colors">
                <input type="file" multiple accept="image/*" className="hidden" onChange={handleDeliveryFileChange} />
                <Camera className="w-5 h-5 text-slate-500 mb-1" />
                <span className="text-xs font-medium text-slate-700">{isCompressing ? 'Mengompres...' : 'Pilih atau ambil foto'}</span>
              </label>

              {deliveryPhotos.length > 0 && (
                <div className="grid grid-cols-3 gap-2">
                  {deliveryPhotos.map((photo, idx) => (
                    <div key={idx} className="relative aspect-square rounded-lg overflow-hidden border border-slate-200">
                      <img src={photo} alt={`Bukti ${idx + 1}`} className="w-full h-full object-cover" />
                      <button
                        type="button"
                        aria-label="Hapus foto"
                        onClick={() => removeDeliveryPhoto(idx)}
                        className="absolute top-1 right-1 h-5 w-5 rounded bg-rose-600 text-white flex items-center justify-center cursor-pointer"
                      >
                        <Trash2 className="w-3 h-3" />
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <GlassSlideToConfirm
              size="md"
              pendingLabel="Menyimpan..."
              successLabel="Selesai"
              errorLabel="Gagal"
              fillClassName="bg-emerald-600 text-white"
              disabled={deliveryPhotos.length === 0 || isActionLoading || isCompressing}
              onConfirm={() => handleUpdateOrderStatus(completingOrder.id, 'delivered', { deliveryProofUrls: deliveryPhotos })}
            >
              Geser untuk tandai galon sudah sampai
            </GlassSlideToConfirm>
          </div>
        )}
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
              <button type="button" onClick={() => { setViewingImages(null); setActiveViewIdx(0); }} className="px-4 py-1.5 rounded-lg border border-slate-200 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer">
                Tutup
              </button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
};

export default TukangGalonDashboard;
