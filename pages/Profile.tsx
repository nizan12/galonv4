import React, { useState, useRef, useEffect } from 'react';
import { db, auth } from '../firebase';
import { doc, updateDoc } from 'firebase/firestore';
import {
  EmailAuthProvider,
  reauthenticateWithCredential,
  updateProfile,
  updatePassword
} from '@firebase/auth';
import { UserProfile } from '../types';
import { useToast } from '../context/ToastContext';
import { GlassButton } from '@/components/liquid-glass';
import { GlassInput } from '@/components/liquid-glass/glass-input';
import AndroidAppBanner from '../components/AndroidAppBanner';
import { Camera, Eye, EyeOff, Lock, Phone, User as UserIcon, Mail } from 'lucide-react';

interface ProfileProps {
  user: UserProfile;
  onUpdate: (updatedUser: UserProfile) => void;
  embedded?: boolean;
}

const Profile: React.FC<ProfileProps> = ({ user, onUpdate, embedded = false }) => {
  const { showToast } = useToast();
  const [displayName, setDisplayName] = useState(user.displayName);
  const [phoneNumber, setPhoneNumber] = useState(user.phoneNumber || '');
  const [savingProfile, setSavingProfile] = useState(false);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showCurrentPassword, setShowCurrentPassword] = useState(false);
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [savingPassword, setSavingPassword] = useState(false);

  const [uploadingPhoto, setUploadingPhoto] = useState(false);
  const fileInputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    setDisplayName(user.displayName);
    setPhoneNumber(user.phoneNumber || '');
  }, [user.displayName, user.phoneNumber]);

  const compressAndGetBase64 = (file: File): Promise<string> =>
    new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.readAsDataURL(file);
      reader.onload = (event) => {
        const img = new Image();
        img.src = event.target?.result as string;
        img.onload = () => {
          const canvas = document.createElement('canvas');
          const MAX_SIZE = 300;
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
          if (!ctx) return reject(new Error('Gagal memproses gambar'));
          ctx.drawImage(img, 0, 0, width, height);
          resolve(canvas.toDataURL('image/jpeg', 0.5));
        };
        img.onerror = () => reject(new Error('File gambar tidak valid'));
      };
      reader.onerror = (err) => reject(err);
    });

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;

    setUploadingPhoto(true);
    try {
      const base64 = await compressAndGetBase64(file);
      await updateDoc(doc(db, 'users', user.uid), { photoUrl: base64 });
      onUpdate({ ...user, photoUrl: base64 });
      showToast('Foto profil diperbarui');
    } catch (error: any) {
      showToast('Gagal memperbarui foto: ' + (error?.message || 'Terjadi kesalahan'), 'error');
    } finally {
      setUploadingPhoto(false);
      if (fileInputRef.current) fileInputRef.current.value = '';
    }
  };

  const handleUpdateProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmedName = displayName.trim();
    const trimmedPhone = phoneNumber.trim();
    if (!trimmedName) {
      showToast('Nama tampilan tidak boleh kosong', 'error');
      return;
    }
    if (user.role !== 'admin' && !trimmedPhone) {
      showToast('Nomor WhatsApp wajib diisi', 'error');
      return;
    }

    setSavingProfile(true);
    try {
      const updates: Partial<UserProfile> = {};
      if (trimmedName !== user.displayName) {
        updates.displayName = trimmedName;
        if (auth.currentUser) await updateProfile(auth.currentUser, { displayName: trimmedName });
      }
      if (trimmedPhone !== (user.phoneNumber || '')) {
        updates.phoneNumber = trimmedPhone;
      }
      if (Object.keys(updates).length > 0) {
        await updateDoc(doc(db, 'users', user.uid), updates);
      }
      onUpdate({ ...user, displayName: trimmedName, phoneNumber: trimmedPhone });
      showToast('Profil berhasil diperbarui');
    } catch (error: any) {
      showToast(error?.message || 'Gagal memperbarui profil', 'error');
    } finally {
      setSavingProfile(false);
    }
  };

  const mapAuthPasswordError = (error: any): string => {
    const code = error?.code || '';
    if (code === 'auth/wrong-password' || code === 'auth/invalid-credential') {
      return 'Password saat ini salah';
    }
    if (code === 'auth/weak-password') {
      return 'Password baru terlalu lemah (minimal 6 karakter)';
    }
    if (code === 'auth/requires-recent-login') {
      return 'Sesi login terlalu lama. Silakan keluar lalu masuk kembali.';
    }
    if (code === 'auth/too-many-requests') {
      return 'Terlalu banyak percobaan. Coba beberapa saat lagi.';
    }
    return error?.message || 'Gagal memperbarui kata sandi';
  };

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!currentPassword) {
      showToast('Masukkan password saat ini terlebih dahulu', 'error');
      return;
    }
    if (newPassword.length < 6) {
      showToast('Password baru minimal 6 karakter', 'error');
      return;
    }
    if (newPassword !== confirmPassword) {
      showToast('Konfirmasi password tidak cocok', 'error');
      return;
    }
    const currentUser = auth.currentUser;
    if (!currentUser || !currentUser.email) {
      showToast('Sesi akun tidak ditemukan. Silakan masuk kembali.', 'error');
      return;
    }

    setSavingPassword(true);
    try {
      const credential = EmailAuthProvider.credential(currentUser.email, currentPassword);
      await reauthenticateWithCredential(currentUser, credential);
      await updatePassword(currentUser, newPassword);
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      showToast('Kata sandi berhasil diperbarui');
    } catch (error: any) {
      showToast(mapAuthPasswordError(error), 'error');
    } finally {
      setSavingPassword(false);
    }
  };

  const roleLabel =
    user.role === 'admin' ? 'Admin' : user.role === 'tukang_galon' ? 'Kurir' : 'Penghuni';

  const roleBadgeClass =
    user.role === 'admin'
      ? 'bg-blue-50 text-blue-700 border-blue-200'
      : user.role === 'tukang_galon'
        ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
        : 'bg-slate-100 text-slate-700 border-slate-200';

  const labelClass = 'text-xs font-medium text-slate-700 mb-1.5 block';

  return (
    <div className={embedded ? 'space-y-6' : 'space-y-6 max-w-4xl mx-auto'}>
      {!embedded && (
        <div>
          <h1 className="text-lg font-semibold text-slate-900">Profil akun</h1>
          <p className="text-xs text-slate-500 mt-0.5">
            Kelola informasi pribadi dan keamanan kata sandi akun Anda
          </p>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 max-w-4xl">
        {/* Informasi Profil */}
        <form onSubmit={handleUpdateProfile} className="bg-white border border-slate-200 rounded-xl p-6 space-y-5">
          <div>
            <h2 className="text-sm font-semibold text-slate-900">Informasi profil</h2>
            <p className="text-xs text-slate-500 mt-0.5">Foto, nama tampilan, dan kontak WhatsApp</p>
          </div>

          <div className="flex items-center gap-4 pb-5 border-b border-slate-100">
            <div className="relative shrink-0">
              <div className="h-16 w-16 rounded-full bg-slate-100 border border-slate-200 overflow-hidden flex items-center justify-center">
                {uploadingPhoto ? (
                  <div className="animate-spin h-5 w-5 border-2 border-slate-200 border-t-blue-600 rounded-full" />
                ) : user.photoUrl ? (
                  <img src={user.photoUrl} alt="Foto profil" className="h-full w-full object-cover" />
                ) : (
                  <span className="text-xl font-semibold text-slate-600 uppercase">
                    {user.displayName?.charAt(0) || '?'}
                  </span>
                )}
              </div>
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                disabled={uploadingPhoto}
                aria-label="Ubah foto profil"
                className="absolute -bottom-1 -right-1 h-7 w-7 rounded-full bg-blue-600 hover:bg-blue-700 text-white flex items-center justify-center border-2 border-white cursor-pointer disabled:opacity-40"
              >
                <Camera className="w-3.5 h-3.5" />
              </button>
              <input type="file" ref={fileInputRef} className="hidden" accept="image/*" onChange={handleFileChange} />
            </div>
            <div className="min-w-0 space-y-1">
              <div className="flex items-center gap-2 flex-wrap">
                <h3 className="text-sm font-semibold text-slate-900 truncate">{user.displayName}</h3>
                <span className={`inline-flex items-center px-2 py-0.5 rounded-full border text-[11px] font-medium ${roleBadgeClass}`}>
                  {roleLabel}
                </span>
              </div>
              <p className="text-xs text-slate-500 truncate">{user.email}</p>
            </div>
          </div>

          <div className="space-y-4">
            <div>
              <label className={labelClass}>Nama tampilan</label>
              <GlassInput
                size="md"
                type="text"
                start={<UserIcon className="w-4 h-4" />}
                value={displayName}
                onValueChange={(next) => setDisplayName(next)}
                clearable={false}
                placeholder="Nama lengkap Anda"
                required
                className="w-full"
              />
            </div>

            <div>
              <label className={labelClass}>Email</label>
              <GlassInput
                size="md"
                type="email"
                start={<Mail className="w-4 h-4" />}
                value={user.email}
                disabled
                clearable={false}
                className="w-full"
              />
            </div>

            <div>
              <label className={labelClass}>
                Nomor WhatsApp{user.role === 'admin' ? ' (opsional)' : ''}
              </label>
              <GlassInput
                size="md"
                type="tel"
                start={<Phone className="w-4 h-4" />}
                value={phoneNumber}
                onValueChange={(next) => setPhoneNumber(next)}
                clearable={false}
                placeholder="08123456789"
                required={user.role !== 'admin'}
                className="w-full"
              />
            </div>
          </div>

          <div className="flex justify-end pt-2">
            <GlassButton
              type="submit"
              size="md"
              material="tinted"
              disabled={savingProfile || uploadingPhoto}
              className="bg-blue-600 text-white"
            >
              {savingProfile ? 'Menyimpan...' : 'Simpan profil'}
            </GlassButton>
          </div>
        </form>

        {/* Keamanan Akun / Ganti Kata Sandi */}
        <form onSubmit={handleChangePassword} className="bg-white border border-slate-200 rounded-xl p-6 space-y-5 flex flex-col">
          <div>
            <h2 className="text-sm font-semibold text-slate-900">Keamanan akun</h2>
            <p className="text-xs text-slate-500 mt-0.5">Masukkan password saat ini untuk memperbarui kata sandi</p>
          </div>

          <div className="space-y-4 flex-1">
            <div>
              <label className={labelClass}>Password saat ini</label>
              <GlassInput
                size="md"
                type={showCurrentPassword ? 'text' : 'password'}
                start={<Lock className="w-4 h-4" />}
                end={
                  <button
                    type="button"
                    onClick={() => setShowCurrentPassword((prev) => !prev)}
                    aria-label={showCurrentPassword ? 'Sembunyikan password saat ini' : 'Lihat password saat ini'}
                    className="flex items-center justify-center text-slate-500 hover:text-slate-800 cursor-pointer"
                  >
                    {showCurrentPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                  </button>
                }
                value={currentPassword}
                onValueChange={(next) => setCurrentPassword(next)}
                clearable={false}
                autoComplete="current-password"
                placeholder="Masukkan password saat ini"
                className="w-full"
              />
            </div>

            <div>
              <label className={labelClass}>Password baru</label>
              <GlassInput
                size="md"
                type={showNewPassword ? 'text' : 'password'}
                start={<Lock className="w-4 h-4" />}
                end={
                  <button
                    type="button"
                    onClick={() => setShowNewPassword((prev) => !prev)}
                    aria-label={showNewPassword ? 'Sembunyikan password baru' : 'Lihat password baru'}
                    className="flex items-center justify-center text-slate-500 hover:text-slate-800 cursor-pointer"
                  >
                    {showNewPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                  </button>
                }
                value={newPassword}
                onValueChange={(next) => setNewPassword(next)}
                clearable={false}
                autoComplete="new-password"
                placeholder="Minimal 6 karakter"
                className="w-full"
              />
            </div>

            <div>
              <label className={labelClass}>Konfirmasi password baru</label>
              <GlassInput
                size="md"
                type={showConfirmPassword ? 'text' : 'password'}
                start={<Lock className="w-4 h-4" />}
                end={
                  <button
                    type="button"
                    onClick={() => setShowConfirmPassword((prev) => !prev)}
                    aria-label={showConfirmPassword ? 'Sembunyikan konfirmasi password' : 'Lihat konfirmasi password'}
                    className="flex items-center justify-center text-slate-500 hover:text-slate-800 cursor-pointer"
                  >
                    {showConfirmPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                  </button>
                }
                value={confirmPassword}
                onValueChange={(next) => setConfirmPassword(next)}
                clearable={false}
                autoComplete="new-password"
                placeholder="Ulangi password baru"
                className="w-full"
              />
            </div>
          </div>

          <div className="flex justify-end pt-2">
            <GlassButton
              type="submit"
              size="md"
              material="tinted"
              disabled={savingPassword}
              className="bg-blue-600 text-white"
            >
              {savingPassword ? 'Memperbarui...' : 'Perbarui kata sandi'}
            </GlassButton>
          </div>
        </form>
      </div>

      {user.role === 'student' && (
        <AndroidAppBanner variant="card" />
      )}
    </div>
  );
};

export default Profile;
