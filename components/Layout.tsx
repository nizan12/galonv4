import React, { useEffect, useState } from 'react';
import { useNavigate, Link, useLocation } from 'react-router-dom';
import { auth } from '../firebase';
import { signOut } from '@firebase/auth';
import { UserProfile } from '../types';
import { useApp } from '../App';
import { GlassTabs } from '@/components/liquid-glass';
import { GlassTabBar } from '@/components/liquid-glass/glass-tab-bar';
import { Droplets, LogOut, Home, User as UserIcon } from 'lucide-react';

interface LayoutProps {
  user: UserProfile | null;
  children: React.ReactNode;
}

const Layout: React.FC<LayoutProps> = ({ user, children }) => {
  const navigate = useNavigate();
  const location = useLocation();
  const { settings } = useApp();

  const handleLogout = async () => {
    try {
      await signOut(auth);
      navigate('/login');
    } catch (error) {
      console.error('Logout failed:', error);
    }
  };

  const roleLabel =
    user?.role === 'admin' ? 'Admin' : user?.role === 'tukang_galon' ? 'Kurir' : 'Penghuni';

  const [isMobile, setIsMobile] = useState(() =>
    typeof window !== 'undefined' ? window.matchMedia('(max-width: 639px)').matches : false
  );
  const [isScrolled, setIsScrolled] = useState(false);

  useEffect(() => {
    const mq = window.matchMedia('(max-width: 639px)');
    const onChange = (e: MediaQueryListEvent) => setIsMobile(e.matches);
    setIsMobile(mq.matches);
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, []);

  useEffect(() => {
    if (!isMobile) {
      setIsScrolled(false);
      return;
    }
    const onScroll = () => setIsScrolled(window.scrollY > 24);
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, [isMobile]);

  const isProfile = location.pathname === '/profile';

  return (
    <div className="min-h-screen flex flex-col bg-[#F8F9FB] text-slate-900">
      <header className="sticky top-0 z-40 h-14 bg-white border-b border-slate-200 px-4 sm:px-6">
        <div className="max-w-6xl mx-auto h-full flex items-center justify-between gap-4">
          <div className="flex items-center gap-5 min-w-0">
            <Link to="/" className="flex items-center gap-2.5 shrink-0">
              <div className="flex h-8 w-8 items-center justify-center overflow-hidden rounded-lg bg-blue-600 text-white shrink-0">
                {settings?.logoUrl ? (
                  <img src={settings.logoUrl} className="w-full h-full object-contain bg-white p-0.5" alt="Logo" />
                ) : (
                  <Droplets className="w-4 h-4" />
                )}
              </div>
              <span className="font-semibold text-sm text-slate-900 tracking-tight">GalonAsrama</span>
            </Link>

            {user && !isMobile && (
              <GlassTabs
                aria-label="Navigasi utama"
                value={isProfile ? '/profile' : '/'}
                onValueChange={(path) => navigate(path)}
                options={[
                  { value: '/', label: 'Beranda' },
                  { value: '/profile', label: 'Profil' }
                ]}
              />
            )}
          </div>

          <div className="flex items-center gap-3 shrink-0">
            {user && (
              <Link to="/profile" className="flex items-center gap-2.5 hover:opacity-80 transition-opacity">
                <div className="h-7 w-7 rounded-full bg-slate-100 border border-slate-200 flex items-center justify-center overflow-hidden shrink-0">
                  {user.photoUrl ? (
                    <img src={user.photoUrl} alt="Avatar" className="w-full h-full object-cover" />
                  ) : (
                    <span className="text-slate-600 font-semibold text-xs">
                      {user.displayName?.charAt(0)?.toUpperCase() || '?'}
                    </span>
                  )}
                </div>
                <div className="hidden sm:flex flex-col leading-tight">
                  <span className="text-xs font-medium text-slate-900 max-w-[140px] truncate">
                    {user.displayName}
                  </span>
                  <span className="text-[11px] text-slate-500">{roleLabel}</span>
                </div>
              </Link>
            )}
            <button
              type="button"
              onClick={handleLogout}
              aria-label="Keluar"
              className="flex h-8 w-8 items-center justify-center rounded-lg text-slate-500 hover:bg-rose-50 hover:text-rose-600 transition-colors cursor-pointer"
              title="Keluar"
            >
              <LogOut className="w-4 h-4" />
            </button>
          </div>
        </div>
      </header>

      <main className="flex-grow max-w-6xl mx-auto w-full px-4 sm:px-6 py-6 pb-28 sm:pb-10">
        {children}
      </main>

      {user && isMobile && (
        <GlassTabBar
          aria-label="Navigasi utama"
          surface="liquid"
          lens="liquid"
          tint={0.55}
          blur={6}
          value={isProfile ? '/profile' : '/'}
          onValueChange={(path) => navigate(path)}
          className={`fixed bottom-4 left-1/2 -translate-x-1/2 z-40 transition-[width] duration-300 ease-out [&_[role=tablist]]:transition-[height] [&_[role=tablist]]:duration-300 [&_[role=tablist]]:ease-out [&_[role=tab]>span:first-child]:transition-[width,height] [&_[role=tab]>span:first-child]:duration-300 ${
            isScrolled
              ? '[&_[role=tablist]]:h-[48px]! [&_[role=tab]>span:first-child]:size-[18px]! [&_[role=tab]]:text-[9px]!'
              : '[&_[role=tab]>span:first-child]:size-[22px]!'
          }`}
          style={{ width: isScrolled ? 164 : 210 }}
          items={[
            { value: '/', label: 'Beranda', icon: <Home /> },
            { value: '/profile', label: 'Profil', icon: <UserIcon /> }
          ]}
        />
      )}
    </div>
  );
};

export default Layout;
