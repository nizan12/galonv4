import React, { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { signInWithEmailAndPassword, sendPasswordResetEmail } from '@firebase/auth';
import { auth } from '../firebase';
import Modal from '../components/Modal';
import { useToast } from '../context/ToastContext';
import { useApp } from '../App';
import { GlassButton } from '@/components/liquid-glass';
import AndroidAppBanner from '../components/AndroidAppBanner';
import ChristmasLoginScene, { CardSnowCap } from '../components/ChristmasLoginScene';
import { Droplets, Snowflake } from 'lucide-react';

const Login: React.FC = () => {
  const { showToast } = useToast();
  const { settings } = useApp();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const [isResetModalOpen, setIsResetModalOpen] = useState(false);
  const [resetEmail, setResetEmail] = useState('');
  const [resetLoading, setResetLoading] = useState(false);

  const navigate = useNavigate();

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    (document.activeElement as HTMLElement | null)?.blur?.();
    setLoading(true);
    setError('');
    try {
      await signInWithEmailAndPassword(auth, email.trim(), password);
      navigate('/');
    } catch (err: any) {
      if (err.code === 'auth/invalid-credential') {
        setError('Email atau password salah. Silakan periksa kembali.');
      } else if (err.code === 'auth/user-not-found') {
        setError('Akun tidak ditemukan.');
      } else if (err.code === 'auth/wrong-password') {
        setError('Kata sandi salah.');
      } else {
        setError('Gagal masuk. Silakan coba lagi nanti.');
      }
    } finally {
      setLoading(false);
    }
  };

  const handleResetPassword = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!resetEmail.trim()) {
      showToast('Masukkan email terlebih dahulu', 'error');
      return;
    }
    setResetLoading(true);
    try {
      await sendPasswordResetEmail(auth, resetEmail.trim());
      showToast('Link reset password dikirim ke email Anda', 'success');
      setIsResetModalOpen(false);
      setResetEmail('');
    } catch (err: any) {
      showToast(err.message, 'error');
    } finally {
      setResetLoading(false);
    }
  };

  return (
    <div className="relative min-h-screen overflow-hidden flex items-center justify-center bg-gradient-to-b from-[#CFE6FA] via-[#E8F4FE] to-[#F7FBFF] px-4 py-12">
      <ChristmasLoginScene />

      <div className="relative z-10 w-full max-w-sm flex flex-col items-center">
        <div className="relative w-full max-w-sm bg-white/92 backdrop-blur-md border border-slate-200/80 rounded-2xl shadow-lg">
          <CardSnowCap />
          <div className="p-8 pt-9">
            <div className="flex flex-col items-center text-center mb-7">
              <div className="inline-flex items-center gap-1.5 rounded-full border border-sky-200 bg-sky-50 px-2.5 py-1 text-[11px] font-medium text-sky-800 mb-4">
                <Snowflake className="w-3.5 h-3.5 text-[#DC2626]" />
                <span>Selamat Natal &amp; Tahun Baru</span>
              </div>
              <div className="h-11 w-11 rounded-xl bg-[#DC2626] text-white flex items-center justify-center overflow-hidden mb-4 shadow-sm">
                {settings?.logoUrl ? (
                  <img src={settings.logoUrl} className="w-full h-full object-contain bg-white p-1" alt="Logo" />
                ) : (
                  <Droplets className="w-5 h-5" />
                )}
              </div>
              <h1 className="text-xl font-semibold text-slate-900 tracking-tight">Masuk ke GalonAsrama</h1>
              <p className="text-xs text-slate-500 mt-1">Kelola jadwal giliran dan pesanan galon kamar</p>
            </div>

            <form className="space-y-4" onSubmit={handleLogin}>
              {error && (
                <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2.5 text-xs font-medium text-rose-700">
                  {error}
                </div>
              )}

              <div>
                <label className="text-xs font-medium text-slate-700 mb-1.5 block">Email</label>
                <input
                  type="email"
                  required
                  className="panel-input"
                  placeholder="nama@email.com"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                />
              </div>

              <div>
                <div className="flex justify-between items-center mb-1.5">
                  <label className="text-xs font-medium text-slate-700">Kata sandi</label>
                  <button
                    type="button"
                    onClick={() => setIsResetModalOpen(true)}
                    className="text-xs font-medium text-[#B91C1C] hover:text-[#991B1B] cursor-pointer"
                  >
                    Lupa password?
                  </button>
                </div>
                <input
                  type="password"
                  required
                  className="panel-input"
                  placeholder="Masukkan kata sandi"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                />
              </div>

              <div className="pt-2">
                <GlassButton
                  type="submit"
                  size="lg"
                  material="tinted"
                  disabled={loading}
                  className="w-full bg-[#B91C1C] text-white"
                >
                  {loading ? 'Memproses...' : 'Masuk'}
                </GlassButton>
              </div>
            </form>

            <p className="text-xs text-slate-500 text-center mt-6">
              Belum punya akun?{' '}
              <Link to="/register" className="text-[#B91C1C] hover:text-[#991B1B] font-medium">
                Daftar
              </Link>
            </p>
          </div>
        </div>

        <AndroidAppBanner variant="compact" />
      </div>

      <Modal isOpen={isResetModalOpen} onClose={() => setIsResetModalOpen(false)} title="Reset kata sandi">
        <form onSubmit={handleResetPassword} className="space-y-4">
          <p className="text-sm text-slate-600">
            Masukkan email akun Anda. Kami akan mengirimkan tautan untuk mengatur ulang kata sandi.
          </p>
          <div>
            <label className="text-xs font-medium text-slate-700 mb-1.5 block">Email</label>
            <input
              type="email"
              required
              className="panel-input"
              placeholder="nama@email.com"
              value={resetEmail}
              onChange={(e) => setResetEmail(e.target.value)}
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setIsResetModalOpen(false)}
              className="px-4 py-2 rounded-lg border border-slate-200 text-sm font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
            >
              Batal
            </button>
            <GlassButton type="submit" size="md" material="tinted" disabled={resetLoading} className="bg-blue-600 text-white">
              {resetLoading ? 'Mengirim...' : 'Kirim link reset'}
            </GlassButton>
          </div>
        </form>
      </Modal>
    </div>
  );
};

export default Login;
