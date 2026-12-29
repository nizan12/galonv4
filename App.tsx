import React, { useState, useEffect, createContext, useContext } from 'react';
import { HashRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import { onAuthStateChanged } from '@firebase/auth';
import { doc, getDoc, setDoc, updateDoc, onSnapshot } from 'firebase/firestore';
import { auth, db } from './firebase';
import { UserProfile, AppSettings } from './types';
import { ToastProvider } from './context/ToastContext';
import { GlassSurfaceProvider } from '@/components/liquid-glass';

import Login from './pages/Login';
import Register from './pages/Register';
import AdminDashboard from './pages/AdminDashboard';
import StudentDashboard from './pages/StudentDashboard';
import TukangGalonDashboard from './pages/TukangGalonDashboard';
import Profile from './pages/Profile';
import Layout from './components/Layout';

interface AppContextType {
  user: UserProfile | null;
  settings: AppSettings | null;
  loading: boolean;
}

const AppContext = createContext<AppContextType>({ user: null, settings: null, loading: true });
export const useApp = () => useContext(AppContext);

const App: React.FC = () => {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [settings, setSettings] = useState<AppSettings | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const unsubSettings = onSnapshot(doc(db, 'settings', 'global'), (snap) => {
      if (snap.exists()) {
        setSettings(snap.data() as AppSettings);
      }
    });

    const unsubscribe = onAuthStateChanged(auth, async (authUser) => {
      if (authUser) {
        try {
          const userDocRef = doc(db, 'users', authUser.uid);
          const userDoc = await getDoc(userDocRef);

          if (userDoc.exists()) {
            setUser({ ...userDoc.data(), uid: authUser.uid } as UserProfile);
          } else {
            const isDefaultAdmin = authUser.email === 'admin@aqua.com';
            const newUser: UserProfile = {
              uid: authUser.uid,
              email: authUser.email || '',
              displayName: isDefaultAdmin ? 'Super Admin' : (authUser.displayName || 'New User'),
              role: isDefaultAdmin ? 'admin' : 'student',
              roomId: null,
              turnOrder: 0,
              bypassQuota: 3,
              maxBypassQuota: 3,
              skipCredits: 0,
              bypassDebt: 0,
              lastQuotaReset: `${new Date().getFullYear()}-${new Date().getMonth() + 1}`,
              status: 'aktif'
            };
            await setDoc(userDocRef, newUser);
            setUser(newUser);
          }
        } catch (error) {
          console.error('Error fetching user profile:', error);
        }
      } else {
        setUser(null);
      }
      setLoading(false);
    });

    return () => {
      unsubscribe();
      unsubSettings();
    };
  }, []);

  useEffect(() => {
    if (user && user.role === 'student') {
      const now = new Date();
      const currentMonthKey = `${now.getFullYear()}-${now.getMonth() + 1}`;

      if (user.lastQuotaReset !== currentMonthKey) {
        const resetQuota = async () => {
          const userRef = doc(db, 'users', user.uid);
          const updatedData = {
            bypassQuota: user.maxBypassQuota || 3,
            lastQuotaReset: currentMonthKey
          };
          await updateDoc(userRef, updatedData);
          setUser(prev => prev ? { ...prev, ...updatedData } : null);
        };
        resetQuota();
      }
    }
  }, [user]);

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-[#F8F9FB]">
        <div className="flex flex-col items-center gap-3">
          <div className="h-7 w-7 rounded-full border-2 border-slate-200 border-t-blue-600 animate-spin" />
          <p className="text-xs font-medium text-slate-500">Memuat profil...</p>
        </div>
      </div>
    );
  }

  return (
    <AppContext.Provider value={{ user, settings, loading }}>
      <GlassSurfaceProvider surface="frosted">
        <ToastProvider>
          <div className="min-h-screen bg-[#F8F9FB] text-slate-900 overflow-x-clip">
            <Router>
              <Routes>
                <Route path="/login" element={user ? <Navigate to="/" replace /> : <Login />} />
                <Route path="/register" element={user ? <Navigate to="/" replace /> : <Register />} />
                <Route
                  path="/"
                  element={
                    user ? (
                      user.role === 'admin' ? (
                        <AdminDashboard user={user} onUpdateUser={(updated) => setUser(updated)} />
                      ) : (
                        <Layout user={user}>
                          {user.role === 'tukang_galon' ? (
                            <TukangGalonDashboard user={user} />
                          ) : (
                            <StudentDashboard user={user} />
                          )}
                        </Layout>
                      )
                    ) : (
                      <Navigate to="/login" replace />
                    )
                  }
                />
                <Route
                  path="/profile"
                  element={
                    user ? (
                      user.role === 'admin' ? (
                        <AdminDashboard user={user} onUpdateUser={(updated) => setUser(updated)} initialSection="profile" />
                      ) : (
                        <Layout user={user}>
                          <Profile user={user} onUpdate={(updated) => setUser(updated)} />
                        </Layout>
                      )
                    ) : (
                      <Navigate to="/login" replace />
                    )
                  }
                />
                <Route path="*" element={<Navigate to="/" replace />} />
              </Routes>
            </Router>
          </div>
        </ToastProvider>
      </GlassSurfaceProvider>
    </AppContext.Provider>
  );
};

export default App;
