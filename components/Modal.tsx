import React from 'react';
import { X } from 'lucide-react';
import {
  GlassDialog,
  GlassDialogClose,
  GlassDialogContent,
  GlassDialogTitle
} from '@/components/liquid-glass/glass-dialog';

interface ModalProps {
  isOpen: boolean;
  onClose: () => void;
  title: string;
  children: React.ReactNode;
  maxWidth?: string;
  scrollable?: boolean;
}

const Modal: React.FC<ModalProps> = ({
  isOpen,
  onClose,
  title,
  children,
  maxWidth = 'max-w-lg',
  scrollable = true
}) => {
  return (
    <GlassDialog
      open={isOpen}
      onOpenChange={(open) => {
        if (!open) onClose();
      }}
    >
      <GlassDialogContent
        tint={0.88}
        blur={20}
        className={`glass-modal-popover w-[calc(100%-2rem)]! ${maxWidth} rounded-[28px]! p-6! text-slate-900`}
      >
        <div className="shrink-0 flex items-center justify-between gap-4 pb-3 border-b border-slate-900/10">
          <GlassDialogTitle className="text-base font-semibold text-slate-900 truncate">
            {title}
          </GlassDialogTitle>
          <GlassDialogClose
            variant="quiet"
            aria-label="Tutup"
            className="h-8! w-8! p-0! shrink-0"
          >
            <X className="w-4 h-4" />
          </GlassDialogClose>
        </div>

        <div
          className={`min-h-0 flex-1 ${
            scrollable ? 'overflow-y-auto overflow-x-hidden custom-scrollbar -mx-3 px-3 py-2' : 'overflow-hidden pt-3'
          }`}
        >
          {children}
        </div>
      </GlassDialogContent>
    </GlassDialog>
  );
};

export default Modal;
