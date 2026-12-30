import React, { useEffect, useRef, useState } from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { GlassButton } from '@/components/liquid-glass';
import Modal from './Modal';

interface ImagePreviewModalProps {
  images: string[] | null;
  onClose: () => void;
  title?: string;
}

const ImagePreviewModal: React.FC<ImagePreviewModalProps> = ({
  images,
  onClose,
  title = 'Bukti foto'
}) => {
  const isOpen = Boolean(images && images.length > 0);
  // Simpan daftar foto terakhir agar animasi tutup GlassDialog tidak kolaps ("jeglek")
  const [renderedImages, setRenderedImages] = useState<string[]>([]);
  const [activeIdx, setActiveIdx] = useState(0);
  const touchStartX = useRef<number | null>(null);
  const touchEndX = useRef<number | null>(null);

  useEffect(() => {
    if (images && images.length > 0) {
      setRenderedImages(images);
      setActiveIdx(0);
    }
  }, [images]);

  useEffect(() => {
    if (!isOpen || renderedImages.length <= 1) return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'ArrowRight') {
        setActiveIdx((prev) => (prev + 1) % renderedImages.length);
      } else if (e.key === 'ArrowLeft') {
        setActiveIdx((prev) => (prev - 1 + renderedImages.length) % renderedImages.length);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, renderedImages.length]);

  const handleTouchStart = (e: React.TouchEvent) => {
    touchStartX.current = e.targetTouches[0]?.clientX ?? null;
    touchEndX.current = null;
  };

  const handleTouchMove = (e: React.TouchEvent) => {
    touchEndX.current = e.targetTouches[0]?.clientX ?? null;
  };

  const handleTouchEnd = () => {
    if (touchStartX.current === null || touchEndX.current === null || renderedImages.length <= 1) return;
    const delta = touchStartX.current - touchEndX.current;
    if (delta > 50) {
      setActiveIdx((prev) => (prev + 1) % renderedImages.length);
    } else if (delta < -50) {
      setActiveIdx((prev) => (prev - 1 + renderedImages.length) % renderedImages.length);
    }
    touchStartX.current = null;
    touchEndX.current = null;
  };

  const total = renderedImages.length;
  const safeIdx = total > 0 ? Math.min(activeIdx, total - 1) : 0;

  return (
    <Modal isOpen={isOpen} onClose={onClose} title={title} maxWidth="max-w-2xl" scrollable={false}>
      <div className="flex flex-col gap-3">
        <div
          className="relative h-[46vh] sm:h-[52vh] max-h-[460px] min-h-[220px] w-full overflow-hidden rounded-2xl border border-slate-200 bg-slate-50 select-none"
          onTouchStart={handleTouchStart}
          onTouchMove={handleTouchMove}
          onTouchEnd={handleTouchEnd}
        >
          <div
            className="flex h-full transition-transform duration-300 ease-out"
            style={{ transform: `translate3d(-${safeIdx * 100}%, 0, 0)` }}
          >
            {renderedImages.map((img, idx) => (
              <div
                key={`${idx}-${img.slice(0, 24)}`}
                className="min-w-full h-full flex items-center justify-center p-2 sm:p-3"
              >
                <img
                  src={img}
                  alt={`Bukti ${idx + 1}`}
                  draggable={false}
                  className="max-w-full max-h-full w-auto h-auto object-contain rounded-lg select-none"
                />
              </div>
            ))}
          </div>

          {total > 1 && (
            <>
              <button
                type="button"
                aria-label="Sebelumnya"
                onClick={() => setActiveIdx((prev) => (prev - 1 + total) % total)}
                className="absolute left-3 top-1/2 -translate-y-1/2 h-9 w-9 rounded-full bg-white/95 border border-slate-200 shadow-sm text-slate-700 hover:bg-white flex items-center justify-center transition-colors cursor-pointer"
              >
                <ChevronLeft className="w-4 h-4" />
              </button>
              <button
                type="button"
                aria-label="Selanjutnya"
                onClick={() => setActiveIdx((prev) => (prev + 1) % total)}
                className="absolute right-3 top-1/2 -translate-y-1/2 h-9 w-9 rounded-full bg-white/95 border border-slate-200 shadow-sm text-slate-700 hover:bg-white flex items-center justify-center transition-colors cursor-pointer"
              >
                <ChevronRight className="w-4 h-4" />
              </button>
            </>
          )}
        </div>

        <div className="flex items-center justify-between gap-3">
          <span className="text-xs text-slate-500 tabular-nums">
            {total > 0 ? `Foto ${safeIdx + 1} dari ${total}` : ''}
          </span>
          <GlassButton size="sm" onClick={onClose}>
            Tutup
          </GlassButton>
        </div>
      </div>
    </Modal>
  );
};

export default ImagePreviewModal;
