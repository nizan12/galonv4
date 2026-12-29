import { auth } from '../firebase';

/**
 * GalonAsrama WhatsApp Utility.
 * Sends messages through a server-side endpoint (/api/send-wa) so the Fonnte API key
 * is never exposed in the client bundle.
 */
const WA_ENDPOINT = import.meta.env.VITE_WA_API_ENDPOINT || '/api/send-wa';

export const sendWA = async (target: string, message: string) => {
  if (!target || target === '-' || target.trim() === '') return;

  let cleaned = target.replace(/\D/g, '');
  if (cleaned.startsWith('0')) {
    cleaned = '62' + cleaned.slice(1);
  } else if (!cleaned.startsWith('62')) {
    cleaned = '62' + cleaned;
  }

  const currentUser = auth.currentUser;
  if (!currentUser) {
    console.warn('WhatsApp notification skipped: user not authenticated');
    return;
  }

  try {
    const idToken = await currentUser.getIdToken();
    const response = await fetch(WA_ENDPOINT, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${idToken}`
      },
      body: JSON.stringify({
        target: cleaned,
        message
      })
    });

    if (!response.ok) {
      console.warn('WhatsApp endpoint unavailable or rejected request:', response.status);
      return;
    }

    const result = await response.json();
    if (!result?.status) {
      console.error('WhatsApp API Error:', result?.reason);
    }
    return result;
  } catch (error) {
    console.warn('Failed to reach WhatsApp notification endpoint:', error);
  }
};
