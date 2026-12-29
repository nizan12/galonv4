import React, { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { createUserWithEmailAndPassword, updateProfile } from '@firebase/auth';
import { doc, setDoc } from 'firebase/firestore';
import { auth, db } from '../firebase';
import { UserProfile } from '../types';
import { useApp } from '../App';
import { GlassButton } from '@/components/liquid-glass';
import { Droplets } from 'lucide-react';

const Register: React.FC = () => {
  const { settings } = useApp();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [phoneNumber, setPhoneNumber] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();

  const handleRegister = async (e: React.FormEvent) => {
    e.preventDefault();
    (document.activeElement as HTMLElement | null)?.blur?.();
    setError('');

    if (password !== confirmPassword) {
      setError('Password konfirmasi tidak cocok');
      return;
    }

    if (password.length < 6) {
      setError('Password minimal harus 6 karakter');
      return;
    }

    setLoading(true);
    try {
      const userCredential = await createUserWithEmailAndPassword(auth, email.trim(), password);
      const user = userCredential.user;

      await updateProfile(user, { displayName: name });

      const newUser: UserProfile = {
        uid: user.uid,
        email: email.trim(),
        displayName: name,
        role: 'student',
        roomId: null,
        turnOrder: 0,
        phoneNumber: phoneNumber.trim(),
        bypassQuota: 3,
        maxBypassQuota: 3,
        skipCredits: 0,
        bypassDebt: 0,
        lastQuotaReset: `${new Date().getFullYear()}-${new Date().getMonth() + 1}`,
        status: 'aktif'
      };

      await setDoc(doc(db, 'users', user.uid), newUser);
      navigate('/');
    } catch (err: any) {
      if (err.code === 'auth/email-already-in-use') {
        setError('Email sudah terdaftar di sistem.');
      } else {
        setError('Gagal mendaftar. Silakan coba lagi nanti.');
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-[#F8F9FB] px-4 py-12">
      <div className="w-full max-w-md bg-white border border-slate-200 rounded-2xl p-8 shadow-sm">
        <div className="flex flex-col items-center text-center mb-7">
          <div className="h-11 w-11 rounded-xl bg-blue-600 text-white flex items-center justify-center overflow-hidden mb-4">
            {settings?.logoUrl ? (
              <img src={settings.logoUrl} className="w-full h-full object-contain bg-white p-1" alt="Logo" />
            ) : (
              <Droplets className="w-5 h-5" />
            )}
          </div>
          <h1 className="text-xl font-semibold text-slate-900 tracking-tight">Daftar akun baru</h1>
          <p className="text-xs text-slate-500 mt-1">Pendaftaran penghuni asrama GalonAsrama</p>
        </div>

        <form className="space-y-4" onSubmit={handleRegister}>
          {error && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2.5 text-xs font-medium text-rose-700">
              {error}
            </div>
          )}

          <div>
            <label className="text-xs font-medium text-slate-700 mb-1.5 block">Nama lengkap</label>
            <input type="text" required className="panel-input" placeholder="Budi Santoso" value={name} onChange={(e) => setName(e.target.value)} />
          </div>

          <div>
            <label className="text-xs font-medium text-slate-700 mb-1.5 block">Email</label>
            <input type="email" required className="panel-input" placeholder="nama@email.com" value={email} onChange={(e) => setEmail(e.target.value)} />
          </div>

          <div>
            <label className="text-xs font-medium text-slate-700 mb-1.5 block">Nomor WhatsApp</label>
            <input type="tel" required className="panel-input" placeholder="08123456789" value={phoneNumber} onChange={(e) => setPhoneNumber(e.target.value)} />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="text-xs font-medium text-slate-700 mb-1.5 block">Password</label>
              <input type="password" required className="panel-input" placeholder="Min. 6 karakter" value={password} onChange={(e) => setPassword(e.target.value)} />
            </div>
            <div>
              <label className="text-xs font-medium text-slate-700 mb-1.5 block">Konfirmasi</label>
              <input type="password" required className="panel-input" placeholder="Ulangi password" value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} />
            </div>
          </div>

          <div className="pt-2">
            <GlassButton type="submit" size="lg" material="tinted" disabled={loading} className="w-full bg-blue-600 text-white">
              {loading ? 'Mendaftarkan...' : 'Daftar'}
            </GlassButton>
          </div>
        </form>

        <p className="text-xs text-slate-500 text-center mt-6">
          Sudah punya akun?{' '}
          <Link to="/login" className="text-blue-600 hover:text-blue-700 font-medium">
            Masuk
          </Link>
        </p>
      </div>
    </div>
  );
};

export default Register;
