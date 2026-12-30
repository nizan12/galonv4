import React, { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { signInWithEmailAndPassword, sendPasswordResetEmail } from '@firebase/auth';
import { auth } from '../firebase';
import Modal from '../components/Modal';
import { useToast } from '../context/ToastContext';
import { useApp } from '../App';
import { GlassButton } from '@/components/liquid-glass';
import AndroidAppBanner from '../components/AndroidAppBanner';
import { Droplets, Snowflake } from 'lucide-react';

const SNOWFLAKES = [
  { left: '4%', size: 4, duration: '11s', delay: '-1s', opacity: 0.55, drift: '14px' },
  { left: '9%', size: 3, duration: '14s', delay: '-6s', opacity: 0.4, drift: '-12px' },
  { left: '15%', size: 5, duration: '10s', delay: '-3s', opacity: 0.65, drift: '18px' },
  { left: '21%', size: 3, duration: '15s', delay: '-8s', opacity: 0.35, drift: '-10px' },
  { left: '27%', size: 4, duration: '12s', delay: '-2s', opacity: 0.5, drift: '12px' },
  { left: '33%', size: 6, duration: '9.5s', delay: '-5s', opacity: 0.6, drift: '-16px' },
  { left: '39%', size: 3, duration: '16s', delay: '-10s', opacity: 0.38, drift: '10px' },
  { left: '45%', size: 4, duration: '13s', delay: '-4s', opacity: 0.5, drift: '-14px' },
  { left: '51%', size: 5, duration: '11.5s', delay: '-7s', opacity: 0.62, drift: '16px' },
  { left: '57%', size: 3, duration: '14.5s', delay: '-1.5s', opacity: 0.42, drift: '-12px' },
  { left: '63%', size: 4, duration: '10.5s', delay: '-9s', opacity: 0.55, drift: '14px' },
  { left: '69%', size: 6, duration: '12.5s', delay: '-3.5s', opacity: 0.58, drift: '-18px' },
  { left: '75%', size: 3, duration: '15.5s', delay: '-6.5s', opacity: 0.36, drift: '10px' },
  { left: '81%', size: 4, duration: '11s', delay: '-2.5s', opacity: 0.52, drift: '-14px' },
  { left: '87%', size: 5, duration: '13.5s', delay: '-8.5s', opacity: 0.6, drift: '16px' },
  { left: '93%', size: 3, duration: '12s', delay: '-4.5s', opacity: 0.44, drift: '-12px' },
  { left: '12%', size: 4, duration: '17s', delay: '-11s', opacity: 0.32, drift: '12px' },
  { left: '36%', size: 5, duration: '13s', delay: '-12s', opacity: 0.45, drift: '-14px' },
  { left: '59%', size: 3, duration: '16.5s', delay: '-5.5s', opacity: 0.35, drift: '12px' },
  { left: '78%', size: 5, duration: '10.8s', delay: '-7.5s', opacity: 0.5, drift: '-16px' },
  { left: '24%', size: 3, duration: '18s', delay: '-3s', opacity: 0.3, drift: '10px' },
  { left: '48%', size: 4, duration: '14s', delay: '-13s', opacity: 0.42, drift: '-10px' },
  { left: '72%', size: 4, duration: '12.2s', delay: '-1.8s', opacity: 0.48, drift: '14px' },
  { left: '96%', size: 4, duration: '15s', delay: '-9.5s', opacity: 0.4, drift: '-12px' }
];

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
    <div className="relative min-h-screen overflow-hidden flex items-center justify-center bg-gradient-to-b from-[#0E241E] via-[#133028] to-[#1A3D32] px-4 py-12">
      {/* Subtle warm fairy-light wire along top edge */}
      <svg
        aria-hidden="true"
        viewBox="0 0 1200 72"
        preserveAspectRatio="none"
        className="pointer-events-none select-none absolute top-0 left-0 w-full h-14 sm:h-16 opacity-90"
      >
        <path
          d="M0 10 Q150 56 300 18 T600 24 T900 16 T1200 22"
          fill="none"
          stroke="rgba(255,255,255,0.2)"
          strokeWidth="1.5"
        />
        {[
          { cx: 88, cy: 29, fill: '#FDE68A' },
          { cx: 182, cy: 36, fill: '#FCA5A5' },
          { cx: 280, cy: 22, fill: '#FCD34D' },
          { cx: 392, cy: 14, fill: '#86EFAC' },
          { cx: 495, cy: 12, fill: '#FDE68A' },
          { cx: 600, cy: 24, fill: '#FCA5A5' },
          { cx: 710, cy: 34, fill: '#FCD34D' },
          { cx: 820, cy: 28, fill: '#86EFAC' },
          { cx: 928, cy: 15, fill: '#FDE68A' },
          { cx: 1038, cy: 13, fill: '#FCA5A5' },
          { cx: 1138, cy: 18, fill: '#FCD34D' }
        ].map((bulb, i) => (
          <g key={i}>
            <circle cx={bulb.cx} cy={bulb.cy} r="9" fill={bulb.fill} opacity="0.18" />
            <circle cx={bulb.cx} cy={bulb.cy} r="3.2" fill={bulb.fill} />
          </g>
        ))}
      </svg>

      {/* Gentle CSS snowfall */}
      <div aria-hidden="true" className="pointer-events-none select-none absolute inset-0 overflow-hidden">
        {SNOWFLAKES.map((flake, i) => (
          <span
            key={i}
            className="christmas-flake"
            style={
              {
                left: flake.left,
                width: `${flake.size}px`,
                height: `${flake.size}px`,
                animationDuration: flake.duration,
                animationDelay: flake.delay,
                '--flake-opacity': flake.opacity,
                '--flake-drift': flake.drift
              } as React.CSSProperties
            }
          />
        ))}
      </div>

      <div className="relative z-10 w-full max-w-sm flex flex-col items-center">
        <div className="w-full max-w-sm bg-white/95 backdrop-blur-md border border-white/60 rounded-2xl overflow-hidden shadow-2xl">
          <div className="h-1 w-full bg-gradient-to-r from-[#B91C1C] via-[#D97706] to-[#15803D]" />
          <div className="p-8">
            <div className="flex flex-col items-center text-center mb-7">
              <div className="inline-flex items-center gap-1.5 rounded-full border border-emerald-200 bg-emerald-50 px-2.5 py-1 text-[11px] font-medium text-emerald-800 mb-4">
                <Snowflake className="w-3.5 h-3.5 text-[#B91C1C]" />
                <span>Selamat Natal &amp; Tahun Baru</span>
              </div>
              <div className="h-11 w-11 rounded-xl bg-[#B91C1C] text-white flex items-center justify-center overflow-hidden mb-4 shadow-sm">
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
