/**
 * Serverless proxy for Fonnte WhatsApp API.
 * Keeps FONNTE_API_KEY strictly on the server (set in Vercel Environment Variables).
 */
export default async function handler(req: any, res: any) {
  if (req.method !== 'POST') {
    return res.status(405).json({ status: false, reason: 'Method not allowed' });
  }

  const fonnteApiKey = process.env.FONNTE_API_KEY;
  if (!fonnteApiKey) {
    return res.status(500).json({ status: false, reason: 'WhatsApp API key not configured on server' });
  }

  const authHeader = req.headers?.authorization || req.headers?.Authorization;
  if (typeof authHeader !== 'string' || !authHeader.startsWith('Bearer ')) {
    return res.status(401).json({ status: false, reason: 'Missing authentication token' });
  }

  const idToken = authHeader.slice(7).trim();
  if (!idToken) {
    return res.status(401).json({ status: false, reason: 'Invalid authentication token' });
  }

  // Verify Firebase ID token when server API key is configured
  const firebaseWebApiKey = process.env.FIREBASE_WEB_API_KEY || process.env.VITE_FIREBASE_API_KEY;
  if (firebaseWebApiKey) {
    try {
      const verifyRes = await fetch(
        `https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${encodeURIComponent(firebaseWebApiKey)}`,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ idToken })
        }
      );
      if (!verifyRes.ok) {
        return res.status(401).json({ status: false, reason: 'Invalid or expired Firebase session' });
      }
      const verifyData = await verifyRes.json();
      if (!Array.isArray(verifyData?.users) || verifyData.users.length === 0) {
        return res.status(401).json({ status: false, reason: 'Unauthorized user' });
      }
    } catch {
      return res.status(502).json({ status: false, reason: 'Failed to verify authentication token' });
    }
  }

  const rawTarget = typeof req.body?.target === 'string' ? req.body.target : '';
  const rawMessage = typeof req.body?.message === 'string' ? req.body.message.trim() : '';

  const cleanedTarget = rawTarget.replace(/\D/g, '');
  if (cleanedTarget.length < 8 || cleanedTarget.length > 15) {
    return res.status(400).json({ status: false, reason: 'Invalid phone number' });
  }
  if (!rawMessage || rawMessage.length > 2000) {
    return res.status(400).json({ status: false, reason: 'Invalid message length' });
  }

  try {
    const response = await fetch('https://api.fonnte.com/send', {
      method: 'POST',
      headers: {
        Authorization: fonnteApiKey,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        target: cleanedTarget,
        message: rawMessage,
        countryCode: '62'
      })
    });

    const result = await response.json();
    return res.status(response.ok ? 200 : 502).json(result);
  } catch {
    return res.status(502).json({ status: false, reason: 'Failed to connect to Fonnte API' });
  }
}
