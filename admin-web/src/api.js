export const API = (import.meta.env.VITE_API_URL || 'http://localhost:3000/api').replace(/\/$/, '');
const API_ORIGIN = API.replace(/\/api$/, '');

export function resolveUploadUrl(url) {
  if (!url) return '';
  if (url.startsWith('http://') || url.startsWith('https://') || url.startsWith('blob:')) return url;
  return `${API_ORIGIN}${url.startsWith('/') ? '' : '/'}${url}`;
}

export function getStoredTokens() {
  return {
    accessToken: localStorage.getItem('admin_token'),
    refreshToken: localStorage.getItem('admin_refresh_token'),
  };
}

export function saveStoredTokens(accessToken, refreshToken) {
  if (accessToken) localStorage.setItem('admin_token', accessToken);
  if (refreshToken) localStorage.setItem('admin_refresh_token', refreshToken);
}

export function clearStoredSession() {
  localStorage.removeItem('admin_token');
  localStorage.removeItem('admin_refresh_token');
  localStorage.removeItem('admin_user');
}

let inflightRefresh = null;

async function refreshAccessToken() {
  if (inflightRefresh) return inflightRefresh;
  const { refreshToken } = getStoredTokens();
  if (!refreshToken) return null;

  inflightRefresh = (async () => {
    try {
      const res = await fetch(`${API}/auth/refresh-token`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refresh_token: refreshToken }),
      });
      if (!res.ok) return null;
      const body = await res.json();
      const newAccess = body?.data?.access_token;
      const newRefresh = body?.data?.refresh_token;
      if (!newAccess) return null;
      saveStoredTokens(newAccess, newRefresh);
      return newAccess;
    } catch {
      return null;
    } finally {
      inflightRefresh = null;
    }
  })();

  return inflightRefresh;
}

async function fetchWithAuth(path, opts = {}, callbacks = {}) {
  const { onUnauth, onTokenRefreshed } = callbacks;
  const doFetch = (token) => {
    const headers = {
      ...(opts.body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(opts.headers || {}),
    };
    return fetch(API + path, { ...opts, headers });
  };

  let res = await doFetch(getStoredTokens().accessToken);

  if (res.status === 401) {
    const refreshed = await refreshAccessToken();
    if (refreshed) {
      onTokenRefreshed?.(refreshed);
      res = await doFetch(refreshed);
    }
  }

  if (res.status === 401) {
    onUnauth?.();
    let msg = 'Phiên đăng nhập đã hết hạn';
    try {
      const body = await res.json();
      if (body?.message) msg = body.message;
    } catch {
      // ignore non-json error body
    }
    throw new Error(msg);
  }

  return res;
}

export async function apiFetch(path, opts = {}, callbacks = {}) {
  const res = await fetchWithAuth(path, opts, callbacks);
  const data = await res.json();
  if (!res.ok) throw new Error(data?.message || `Lỗi API (${res.status})`);
  return data;
}

export async function fetchProtectedBlobUrl(path, callbacks = {}) {
  const res = await fetchWithAuth(path, { method: 'GET' }, callbacks);
  if (!res.ok) {
    let msg = `Không thể tải tệp (${res.status})`;
    try {
      const body = await res.json();
      if (body?.message) msg = body.message;
    } catch {
      // ignore
    }
    throw new Error(msg);
  }
  const blob = await res.blob();
  return URL.createObjectURL(blob);
}
