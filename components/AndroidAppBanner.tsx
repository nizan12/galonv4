import React, { useEffect, useState } from 'react';
import { Download, Smartphone, X } from 'lucide-react';
import { GlassButton } from '@/components/liquid-glass';

const RELEASES_PAGE_URL = 'https://github.com/nizan12/galonv4/releases/latest';
const RELEASES_API_URL = 'https://api.github.com/repos/nizan12/galonv4/releases/latest';
const DISMISS_KEY = 'galonasrama_android_banner_dismissed';

interface ReleaseMeta {
  version: string | null;
  downloadUrl: string;
}

let cachedRelease: ReleaseMeta | null = null;
let releaseRequest: Promise<ReleaseMeta> | null = null;

async function fetchLatestAndroidRelease(): Promise<ReleaseMeta> {
  if (cachedRelease) return cachedRelease;
  if (releaseRequest) return releaseRequest;

  releaseRequest = (async () => {
    try {
      const res = await fetch(RELEASES_API_URL, {
        headers: { Accept: 'application/vnd.github+json' }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = await res.json();
      const tag = typeof data?.tag_name === 'string' && data.tag_name.trim() ? data.tag_name.trim() : null;
      const assets = Array.isArray(data?.assets) ? data.assets : [];
      const releaseApk = assets.find(
        (a: any) =>
          typeof a?.name === 'string' &&
          a.name.toLowerCase().endsWith('.apk') &&
          a.name.toLowerCase().includes('release') &&
          typeof a?.browser_download_url === 'string'
      );
      const anyApk = assets.find(
        (a: any) =>
          typeof a?.name === 'string' &&
          a.name.toLowerCase().endsWith('.apk') &&
          typeof a?.browser_download_url === 'string'
      );
      const meta: ReleaseMeta = {
        version: tag,
        downloadUrl: releaseApk?.browser_download_url || anyApk?.browser_download_url || RELEASES_PAGE_URL
      };
      cachedRelease = meta;
      return meta;
    } catch {
      return {
        version: null,
        downloadUrl: RELEASES_PAGE_URL
      };
    } finally {
      releaseRequest = null;
    }
  })();

  return releaseRequest;
}

interface AndroidAppBannerProps {
  variant?: 'compact' | 'banner' | 'card';
  dismissible?: boolean;
}

const AndroidAppBanner: React.FC<AndroidAppBannerProps> = ({
  variant = 'banner',
  dismissible = false
}) => {
  const [meta, setMeta] = useState<ReleaseMeta>(
    () => cachedRelease ?? { version: null, downloadUrl: RELEASES_PAGE_URL }
  );
  const [dismissed, setDismissed] = useState<boolean>(() => {
    if (!dismissible) return false;
    try {
      return localStorage.getItem(DISMISS_KEY) === '1';
    } catch {
      return false;
    }
  });

  useEffect(() => {
    let active = true;
    fetchLatestAndroidRelease().then((res) => {
      if (active) setMeta(res);
    });
    return () => {
      active = false;
    };
  }, []);

  const handleDismiss = () => {
    setDismissed(true);
    try {
      localStorage.setItem(DISMISS_KEY, '1');
    } catch {
      // ignore storage errors
    }
  };

  if (dismissed) return null;

  const openDownload = () => {
    window.open(meta.downloadUrl, '_blank', 'noopener,noreferrer');
  };

  if (variant === 'compact') {
    return (
      <div className="w-full max-w-sm mt-3 bg-white border border-slate-200 rounded-2xl px-4 py-3.5 shadow-sm flex items-center justify-between gap-3">
        <div className="flex items-center gap-3 min-w-0">
          <div className="h-9 w-9 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
            <Smartphone className="w-4 h-4" />
          </div>
          <div className="min-w-0">
            <p className="text-xs font-semibold text-slate-900 truncate">Tersedia versi Android</p>
            <p className="text-[11px] text-slate-500 truncate">
              {meta.version ? `Rilis terbaru ${meta.version}` : 'Unduh aplikasi mobile'}
            </p>
          </div>
        </div>
        <a
          href={meta.downloadUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-slate-200 text-xs font-medium text-blue-600 hover:bg-blue-50 hover:border-blue-200 transition-colors shrink-0"
        >
          <Download className="w-3.5 h-3.5" />
          Unduh
        </a>
      </div>
    );
  }

  if (variant === 'card') {
    return (
      <div className="bg-white border border-slate-200 rounded-2xl p-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-start gap-3.5">
          <div className="h-10 w-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
            <Smartphone className="w-5 h-5" />
          </div>
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <h2 className="text-sm font-semibold text-slate-900">Aplikasi Android</h2>
              {meta.version && (
                <span className="text-[11px] font-medium text-blue-700 bg-blue-50 px-2 py-0.5 rounded-full">
                  {meta.version}
                </span>
              )}
            </div>
            <p className="text-xs text-slate-500 mt-1">
              Pantau giliran, lapor air habis, dan konfirmasi pembelian lebih praktis langsung dari HP Android Anda.
            </p>
          </div>
        </div>
        <GlassButton
          type="button"
          size="sm"
          material="tinted"
          className="bg-blue-600 text-white shrink-0"
          onClick={openDownload}
        >
          <Download className="w-3.5 h-3.5 mr-1.5 inline-block" />
          Unduh APK
        </GlassButton>
      </div>
    );
  }

  return (
    <div className="bg-white border border-slate-200 rounded-xl px-5 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
      <div className="flex items-start gap-3 min-w-0">
        <div className="h-9 w-9 rounded-lg bg-blue-50 text-blue-600 flex items-center justify-center shrink-0 mt-0.5 sm:mt-0">
          <Smartphone className="w-4 h-4" />
        </div>
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <p className="text-sm font-medium text-slate-900">Aplikasi Android GalonAsrama tersedia</p>
            {meta.version && (
              <span className="text-[11px] font-medium text-blue-700 bg-blue-50 px-2 py-0.5 rounded-full">
                {meta.version}
              </span>
            )}
          </div>
          <p className="text-xs text-slate-500 mt-0.5">
            Pantau giliran, lapor air habis, dan konfirmasi pembelian lebih praktis di HP Android.
          </p>
        </div>
      </div>
      <div className="flex items-center gap-2 shrink-0">
        <GlassButton
          type="button"
          size="sm"
          material="tinted"
          className="bg-blue-600 text-white"
          onClick={openDownload}
        >
          <Download className="w-3.5 h-3.5 mr-1.5 inline-block" />
          Unduh APK
        </GlassButton>
        {dismissible && (
          <button
            type="button"
            onClick={handleDismiss}
            aria-label="Tutup informasi aplikasi Android"
            className="h-8 w-8 rounded-lg flex items-center justify-center text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        )}
      </div>
    </div>
  );
};

export default AndroidAppBanner;
