// AION #EXT Web implementation: aion/device@1.0.0
const PREFIX = 'aion_device_secure:';

export async function get_location() {
  if (!navigator.geolocation) throw new Error('location_unavailable: Geolocation API unavailable');
  return new Promise((resolve, reject) => {
    navigator.geolocation.getCurrentPosition(
      (pos) => resolve({
        lat: pos.coords.latitude,
        lng: pos.coords.longitude,
        accuracy_m: pos.coords.accuracy || 0,
        ts: pos.timestamp || Date.now()
      }),
      (err) => reject(new Error(err.code === 1 ? 'permission_denied' : 'location_unavailable'))
    );
  });
}

export function secure_set(key, value) {
  localStorage.setItem(PREFIX + String(key), String(value));
  return true;
}

export function secure_get(key) {
  return localStorage.getItem(PREFIX + String(key)) || '';
}

export function secure_del(key) {
  localStorage.removeItem(PREFIX + String(key));
  return true;
}

export function share(text, title) {
  if (navigator.share) {
    navigator.share({ title: title || document.title, text: String(text) }).catch(() => {});
    return true;
  }
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard.writeText(String(text)).catch(() => {});
    return true;
  }
  return false;
}

export function haptic(style) {
  if (navigator.vibrate) {
    const ms = style === 'heavy' ? 60 : (style === 'light' ? 15 : 30);
    navigator.vibrate(ms);
  }
}

export function app_info() {
  return { name: document.title || 'AION Web App', version: '1.0.0', platform: 'web' };
}
