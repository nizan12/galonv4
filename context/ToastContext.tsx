import React, { createContext, useContext, useCallback } from 'react';
import { GlassToaster, toast } from '@/components/liquid-glass/glass-toast';

export type ToastType = 'success' | 'error' | 'info';

interface ToastContextType {
  showToast: (message: string, type?: ToastType) => void;
}

const ToastContext = createContext<ToastContextType | undefined>(undefined);

export const ToastProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const showToast = useCallback((message: string, type: ToastType = 'success') => {
    if (type === 'success') {
      toast.success(message);
    } else if (type === 'error') {
      toast.error(message);
    } else {
      toast.info(message);
    }
  }, []);

  return (
    <ToastContext.Provider value={{ showToast }}>
      {children}
      <GlassToaster
        gather={true}
        side="top"
        align="end"
        offset={16}
        tint={0.6}
        blur={10.25}
        title="Notifikasi"
        aria-label="Notifikasi"
        labels={{ less: 'Tutup', clear: 'Bersihkan' }}
        className="w-[min(17.5rem,calc(100vw-2rem))]!"
      />
    </ToastContext.Provider>
  );
};

export const useToast = () => {
  const context = useContext(ToastContext);
  if (!context) throw new Error('useToast must be used within ToastProvider');
  return context;
};
