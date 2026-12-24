'use strict';

const BRAND = 'FindTag';

/* ---------- icons (our own line icons, 24 x 24) ---------- */

const ICONS = {
  paw: '<circle cx="5" cy="10.5" r="1.9"/><circle cx="9.2" cy="5.8" r="1.9"/><circle cx="14.8" cy="5.8" r="1.9"/><circle cx="19" cy="10.5" r="1.9"/><path d="M12 11.5c-3 0-5.8 3.4-5.8 6.3 0 1.6 1.2 2.5 2.6 2.5 1.2 0 2-.7 3.2-.7s2 .7 3.2.7c1.4 0 2.6-.9 2.6-2.5 0-2.9-2.8-6.3-5.8-6.3z"/>',
  kid: '<circle cx="12" cy="8" r="5"/><path d="M12 3c0 1.6 1.1 2.6 2.7 2.6"/><path d="M10 8.4h.01M14 8.4h.01"/><path d="M4.5 21c.9-3.9 3.7-6 7.5-6s6.6 2.1 7.5 6"/>',
  bag: '<path d="M9 6V5a3 3 0 0 1 6 0v1"/><path d="M5 11a5 5 0 0 1 5-5h4a5 5 0 0 1 5 5v8a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2z"/><path d="M9 21v-5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v5"/><path d="M9.5 10.5h5"/>',
  key: '<circle cx="8" cy="15.5" r="4.5"/><path d="M11.2 12.3 19.5 4"/><path d="m16 7.5 3 3"/><path d="m13.8 9.700 2 2"/>',
  bike: '<circle cx="5.5" cy="16.500" r="3.700"/><circle cx="18.500" cy="16.500" r="3.700"/><path d="M5.500 16.500 9 9.500h6.500l3 7"/><path d="m9 9.500 3.500 7h-7"/><path d="M7.500 6.500h3M15.500 9.500 14 5.500h3"/>',
  tag: '<path d="M3 11.500V4a1 1 0 0 1 1-1h7.500L21 12.500 12.500 21z"/><circle cx="7.800" cy="7.800" r="1.400"/>',
  pin: '<path d="M12 21.500S5 15.300 5 10a7 7 0 0 1 14 0c0 5.300-7 11.500-7 11.500z"/><circle cx="12" cy="10" r="2.600"/>',
  navigate: '<path d="M3.500 11 20.500 3.500 13 20.500l-2-7.500z"/>',
  refresh: '<path d="M20 11a8 8 0 0 0-14-4.500L4 9"/><path d="M4 4v5h5"/><path d="M4 13a8 8 0 0 0 14 4.500L20 15"/><path d="M20 20v-5h-5"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  back: '<path d="M19 12H5"/><path d="m11 6-6 6 6 6"/>',
  next: '<path d="m9 6 6 6-6 6"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4.500 21c.8-4 3.800-6.200 7.500-6.200s6.700 2.200 7.500 6.200"/>',
  users: '<circle cx="9" cy="8" r="3.500"/><path d="M2.500 20c.7-3.500 3.300-5.300 6.500-5.300s5.800 1.800 6.500 5.300"/><path d="M16 4.700a3.500 3.500 0 0 1 0 6.600"/><path d="M18 15.200c1.900.7 3.100 2.300 3.500 4.800"/>',
  bell: '<path d="M6 10a6 6 0 0 1 12 0c0 5 2 6.500 2 6.500H4S6 15 6 10z"/><path d="M10 20a2.200 2.200 0 0 0 4 0"/>',
  shield: '<path d="m12 3 8 3v5.500c0 4.700-3.200 8-8 9.500-4.800-1.500-8-4.800-8-9.500V6z"/><path d="m8.800 11.800 2.200 2.200 4.200-4.200"/>',
  qr: '<rect x="3.500" y="3.500" width="7" height="7" rx="1.500"/><rect x="13.500" y="3.500" width="7" height="7" rx="1.500"/><rect x="3.500" y="13.500" width="7" height="7" rx="1.500"/><path d="M13.500 13.500h3v3M20.500 13.500v7h-4M13.500 19v1.500"/>',
  clock: '<circle cx="12" cy="12" r="8.500"/><path d="M12 7.500V12l3 2"/>',
  target: '<circle cx="12" cy="12" r="7.500"/><circle cx="12" cy="12" r="2.500"/><path d="M12 1.500v3M12 19.500v3M1.500 12h3M19.500 12h3"/>',
  sliders: '<path d="M4 7h10M18 7h2M4 17h4M12 17h8"/><circle cx="16" cy="7" r="2"/><circle cx="10" cy="17" r="2"/>',
  alert: '<path d="M12 4 2.500 20h19z"/><path d="M12 10v4.500M12 17.300h.01"/>',
  phone: '<path d="M5 4h4l2 5-2.500 1.500a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A15 15 0 0 1 3 6a2 2 0 0 1 2-2z"/>',
  mail: '<rect x="3" y="5" width="18" height="14" rx="2.500"/><path d="m4 7 8 6 8-6"/>',
  lock: '<rect x="4.500" y="10.500" width="15" height="10" rx="2.500"/><path d="M8 10.500V7.500a4 4 0 0 1 8 0v3"/>',
  logout: '<path d="M9 4H5a1 1 0 0 0-1 1v14a1 1 0 0 0 1 1h4"/><path d="m15 8 4 4-4 4"/><path d="M19 12H9"/>',
  trash: '<path d="M4 7h16"/><path d="M9 7V4h6v3"/><path d="m6 7 1 13h10l1-13"/><path d="M10 11v5M14 11v5"/>',
  print: '<path d="M7 8V3h10v5"/><rect x="3" y="8" width="18" height="9" rx="2"/><path d="M7 14h10v7H7z"/>',
  map: '<path d="M9 4 3 6.500V20l6-2.500 6 2.500 6-2.500V4l-6 2.500z"/><path d="M9 4v13.500M15 6.500V20"/>',
  send: '<path d="M21 3 10 14"/><path d="m21 3-7 18-4-7-7-4z"/>',
  check: '<path d="m5 12.500 4.500 4.500L19 7.500"/>',
  radar: '<circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="4.500"/><path d="M12 12 18.500 5.500"/><circle cx="12" cy="12" r="1"/>',
};
const svg = name => `<svg class="icon" viewBox="0 0 24 24" aria-hidden="true">${ICONS[name] || ICONS.tag}</svg>`;

/** An icon as a DOM node. Only the fixed strings above ever go through innerHTML. */
function ic(name) {
  const holder = document.createElement('template');
  holder.innerHTML = svg(name);
  return holder.content.firstChild;
}

const KINDS = { dog: ['paw', 'Dog'], kid: ['kid', 'Kid'], bag: ['bag', 'Bag'], keys: ['key', 'Keys'], bike: ['bike', 'Bike'], other: ['tag', 'Other'] };
const kindIcon = kind => (KINDS[kind] || KINDS.other)[0];
const tile = (kind, size = '') => h('span', { class: `tile ${kind} ${size}`, 'aria-hidden': 'true' }, ic(kindIcon(kind)));

const root = document.getElementById('root');
let me = null;          // null = not asked yet, false = logged out
let cleanup = [];       // timers and maps of the current screen
let screen = 0;         // changes on every navigation, so late replies are ignored
const alerted = new Set();

/* ---------- small helpers ---------- */

function h(tag, props = {}, ...children) {
  const el = document.createElement(tag);
  for (const [key, value] of Object.entries(props)) {
    if (value === undefined || value === null || value === false) continue;
    if (key.startsWith('on')) el.addEventListener(key.slice(2), value);
    else if (key === 'class') el.className = value;
    else if (key in el) el[key] = value;
    else el.setAttribute(key, value);
  }
  el.append(...children.flat().filter(c => c !== null && c !== undefined && c !== false));
  return el;
}

async function api(method, url, body) {
  const response = await fetch(url, {
    method,
    headers: { 'X-App': '1', 'Content-Type': 'application/json' },
    body: body ? JSON.stringify(body) : undefined,
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    if (response.status === 401 && me) { me = false; location.hash = '#/login'; }
    throw new Error(data.error || 'Something went wrong');
  }
  return data;
}

let toastTimer;
function toast(text) {
  const el = document.getElementById('toast');
  el.textContent = text;
  el.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.remove('show'), 3200);
}

/** Runs an action from a button, showing its error instead of failing silently. */
async function act(button, work) {
  button.disabled = true;
  try { await work(); } catch (e) { toast(e.message); }
  button.disabled = false;
}

function ago(t) {
  const s = Math.max(0, Date.now() / 1000 - t);
  if (s < 90) return 'just now';
  if (s < 3600) return Math.round(s / 60) + ' min ago';
  if (s < 86400) return Math.round(s / 3600) + ' h ago';
  const d = Math.round(s / 86400);
  return d + (d === 1 ? ' day ago' : ' days ago');
}
const when = t => new Date(t * 1000).toLocaleString([], { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' });

const meta = (icon, text) => h('span', { class: 'meta' }, ic(icon), text);

function battery(level) {
  const el = ic('tag');
  const width = Math.max(1, Math.round(11 * Number(level) / 100));
  el.innerHTML = `<rect x="2.5" y="7.5" width="16" height="10" rx="2.5"/><path d="M21.5 11v3"/><rect class="fill" x="5" y="10" width="${width}" height="5" rx="1"/>`;
  return h('span', { class: 'meta' + (level <= 20 ? ' low' : '') }, el, level + '%');
}

function facts(tag) {
  if (!tag.last) return h('span', { class: 'metas' }, meta('clock', 'Not seen yet'));
  return h('span', { class: 'metas' },
    meta('clock', ago(tag.last.time)),
    meta('target', `±${Math.round(tag.last.accuracy)} m`),
    tag.battery === null ? null : battery(tag.battery));
}

/** A phone reported this tag in the last few seconds, so the spot is current. */
const isLive = tag => Boolean(tag.last && tag.last.source === 'phone' && Date.now() / 1000 - tag.last.time < 20);

function pill(tag) {
  const [tone, icon, text] = tag.lost ? ['lost', 'alert', 'Lost']
    : tag.outside ? ['warn', 'alert', 'Left zone']
    : isLive(tag) ? ['live', 'radar', 'Live']
    : tag.zone && tag.last ? ['ok', 'shield', 'In zone']
    : tag.last ? ['ok', 'check', 'Seen'] : ['', 'clock', 'Waiting'];
  return h('span', { class: 'pill ' + tone }, ic(icon), text);
}

function topBar(...right) {
  return h('header', { class: 'top' }, h('a', { class: 'logo', href: '#/' }, BRAND), h('div', { class: 'row' }, ...right));
}

const backLink = () => h('a', { class: 'round', href: '#/home', 'aria-label': 'Back' }, ic('back'));

/** Floating bottom bar, like a phone app. */
function dock(active) {
  const item = (key, href, icon, label) => h('a', { href, class: active === key ? 'on' : '', 'aria-current': active === key ? 'page' : null },
    ic(icon), h('span', {}, label));
  return h('nav', { class: 'dock', 'aria-label': 'Main' },
    item('home', '#/home', 'map', 'Tags'),
    h('a', { href: '#/add', class: 'add', 'aria-label': 'Add a new tag' }, ic('plus')),
    item('account', '#/account', 'user', 'Account'));
}

const section = (icon, title, ...children) => h('div', { class: 'card stack' },
  h('div', { class: 'head' }, h('span', { class: 'badge' }, ic(icon)), h('h3', { class: 'display' }, title)),
  ...children);

const field = (icon, input) => h('span', { class: 'field' }, ic(icon), input);

function show(...nodes) {
  root.replaceChildren(...nodes);
  window.scrollTo(0, 0);
}

function every(ms, work) {
  const id = setInterval(work, ms);
  cleanup.push(() => clearInterval(id));
}

/* ---------- map: Google Maps when a key is set up, otherwise OpenStreetMap ---------- */

let mapsKey = null;        // null = not asked yet
let googleLoading;
let googleBroken = false;

function loadGoogle() {
  googleLoading ||= new Promise((resolve, reject) => {
    window.googleMapsReady = () => Promise.all([google.maps.importLibrary('maps'), google.maps.importLibrary('core')]).then(resolve, reject);
    window.gm_authFailure = () => { // Google calls this when it refuses the key
      googleBroken = true;
      toast('Google Maps did not accept the key, showing OpenStreetMap');
      route();
    };
    document.head.append(h('script', {
      src: `https://maps.googleapis.com/maps/api/js?key=${encodeURIComponent(mapsKey)}&v=weekly&loading=async&callback=googleMapsReady`,
      onerror: reject,
    }));
  });
  return googleLoading;
}

/** A map for the current screen: { clear, pin, zone, trail, center, fit }. Null if the user moved on. */
async function makeMap(el) {
  const mine = screen;
  if (mapsKey === null) mapsKey = await api('GET', '/api/config').then(c => c.mapsKey || '').catch(() => null);
  if (mapsKey && !googleBroken) {
    try { await loadGoogle(); } catch { googleBroken = true; }
  }
  if (mine !== screen) return null;
  return mapsKey && !googleBroken ? googleView(el) : osmView(el);
}

// only fixed strings go into this HTML: the icon comes from the KINDS table
const pinHtml = tag => `<div class="pin${tag.lost ? ' lost' : tag.outside ? ' warn' : ''}"><span>${svg(kindIcon(tag.kind))}</span></div>`;

function googleView(el) {
  const map = new google.maps.Map(el, {
    center: { lat: 11, lng: 78 }, zoom: 7, disableDefaultUI: true, zoomControl: true, gestureHandling: 'greedy', clickableIcons: false,
  });
  const at = p => ({ lat: p.lat, lng: p.lon });

  class Pin extends google.maps.OverlayView {
    constructor(position, tag, onClick) {
      super();
      this.position = position;
      this.box = h('div', { title: tag.name, style: 'position:absolute' });
      this.box.innerHTML = pinHtml(tag);
      if (onClick) { this.box.style.cursor = 'pointer'; this.box.addEventListener('click', onClick); }
      google.maps.OverlayView.preventMapHitsFrom(this.box);
    }
    onAdd() { this.getPanes().overlayMouseTarget.append(this.box); }
    draw() {
      const spot = this.getProjection().fromLatLngToDivPixel(new google.maps.LatLng(this.position));
      this.box.style.left = spot.x - 23 + 'px';
      this.box.style.top = spot.y - 55 + 'px';
    }
    onRemove() { this.box.remove(); }
  }

  let drawn = [];
  const add = item => { item.setMap(map); drawn.push(item); };
  const clear = () => { drawn.forEach(item => item.setMap(null)); drawn = []; };
  cleanup.push(clear);
  return {
    clear,
    pin: (tag, point, onClick) => add(new Pin(at(point), tag, onClick)),
    zone: z => add(new google.maps.Circle({ center: at(z), radius: z.radius, strokeColor: '#154586', strokeWeight: 2, fillColor: '#154586', fillOpacity: .07 })),
    uncertainty: p => add(new google.maps.Circle({ center: at(p), radius: p.accuracy, clickable: false, strokeColor: '#ed4027', strokeOpacity: .5, strokeWeight: 1, fillColor: '#ed4027', fillOpacity: .12 })),
    trail: points => add(new google.maps.Polyline({ path: points.map(at), strokeColor: '#ed4027', strokeOpacity: .9, strokeWeight: 3 })),
    center: (p, zoom) => { map.setCenter(at(p)); map.setZoom(zoom); },
    follow: p => map.panTo(at(p)),
    fit: points => {
      const bounds = new google.maps.LatLngBounds();
      points.forEach(p => bounds.extend(at(p)));
      map.fitBounds(bounds, 60);
      google.maps.event.addListenerOnce(map, 'idle', () => { if (map.getZoom() > 15) map.setZoom(15); });
    },
  };
}

function osmView(el) {
  if (!window.L) { el.textContent = 'The map needs an internet connection.'; return null; }
  el.replaceChildren();
  const map = L.map(el, { zoomControl: false }).setView([11.0, 78.0], 7);
  L.control.zoom({ position: 'topright' }).addTo(map);
  L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 19, attribution: '&copy; OpenStreetMap' }).addTo(map);
  const layer = L.layerGroup().addTo(map);
  const resize = setTimeout(() => map.invalidateSize(), 80);
  cleanup.push(() => { clearTimeout(resize); map.remove(); });
  const at = p => [p.lat, p.lon];
  return {
    clear: () => layer.clearLayers(),
    pin: (tag, point, onClick) => {
      const icon = L.divIcon({ className: '', html: pinHtml(tag), iconSize: [46, 46], iconAnchor: [23, 55] });
      const marker = L.marker(at(point), { icon, title: tag.name }).addTo(layer);
      if (onClick) marker.on('click', onClick);
    },
    zone: z => L.circle(at(z), { radius: z.radius, color: '#154586', weight: 2, dashArray: '6 8', fillOpacity: .06 }).addTo(layer),
    uncertainty: p => L.circle(at(p), { radius: p.accuracy, color: '#ed4027', weight: 1, fillOpacity: .12 }).addTo(layer),
    trail: points => L.polyline(points.map(at), { color: '#ed4027', weight: 3, dashArray: '2 8' }).addTo(layer),
    center: (p, zoom) => map.setView(at(p), zoom, { animate: false }),
    follow: p => map.panTo(at(p)),
    fit: points => map.fitBounds(points.map(at), { padding: [60, 60], maxZoom: 15, animate: false }),
  };
}

/* ---------- logged out ---------- */

function landing() {
  const feature = (icon, tone, title, text) => h('div', { class: 'card feature' },
    h('span', { class: 'tile small-tile ' + tone, 'aria-hidden': 'true' }, ic(icon)), h('b', {}, title), h('p', {}, text));
  const step = (icon, title, text) => h('div', {}, h('span', { class: 'badge light' }, ic(icon)), h('b', {}, title), h('p', {}, text));
  show(
    h('div', { class: 'strip' }, 'Smart tags for dogs, kids and the things you love'),
    topBar(h('a', { class: 'btn ghost slim', href: '#/login' }, ic('user'), 'Log in')),
    h('main', { class: 'wrap hero' },
      h('h1', { class: 'display' }, 'Never', h('br'), 'lose', h('br'), 'them.'),
      h('div', { class: 'floating', 'aria-hidden': 'true' }, tile('dog', 'huge'), tile('kid', 'huge'), tile('bag', 'huge')),
      h('p', { class: 'lead' }, 'Clip on a tag, register it in a minute and see where it was last seen on your phone.'),
      h('div', { class: 'row' },
        h('a', { class: 'btn', href: '#/signup' }, 'Get started', ic('next')),
        h('a', { class: 'btn ghost', href: '#/login' }, 'I have an account'))),
    h('section', { class: 'wrap features' },
      feature('pin', 'dog', 'Last seen on a map', 'The latest spot and where it has been.'),
      feature('shield', 'bike', 'Safe zone', 'Draw a circle and get told when a tag is seen outside it.'),
      feature('qr', 'bag', 'Lost mode', 'A finder scans the QR code and can call you.'),
      feature('users', 'keys', 'Family', 'Share a tag with the people who care too.')),
    h('section', { class: 'band' }, h('div', {},
      h('h2', { class: 'display' }, 'Three steps.'),
      h('div', { class: 'steps' },
        step('qr', 'Register', 'Type the code from the box and give your tag a name.'),
        step('tag', 'Attach', 'Put it on a collar, a school bag, a key ring or a bike.'),
        step('pin', 'Find', 'Open the app to see the latest spot, set a safe zone, or mark it lost.')))),
    h('footer', { class: 'foot' }, h('span', {}, `© ${new Date().getFullYear()} ${BRAND}`), h('a', { href: '/privacy.html' }, 'Privacy')));
}

function authView(mode) {
  const signup = mode === 'signup';
  const error = h('p', { class: 'error', hidden: true, role: 'alert' });
  const input = (icon, name, label, type, autocomplete) => h('label', {}, label,
    field(icon, h('input', { name, type, autocomplete, required: true, minLength: type === 'password' && signup ? 8 : 0 })));
  const button = h('button', { class: 'btn block', type: 'submit' }, signup ? 'Create account' : 'Log in', ic('next'));
  const form = h('form', {
    class: 'card stack',
    onsubmit: async event => {
      event.preventDefault();
      error.hidden = true;
      button.disabled = true;
      try {
        await api('POST', signup ? '/api/signup' : '/api/login', Object.fromEntries(new FormData(form)));
        me = null;
        location.hash = '#/home';
      } catch (e) { error.textContent = e.message; error.hidden = false; }
      button.disabled = false;
    },
  },
    signup && input('user', 'name', 'Your name', 'text', 'name'),
    input('mail', 'email', 'Email', 'email', 'email'),
    input('lock', 'password', signup ? 'Password (8 or more characters)' : 'Password', 'password', signup ? 'new-password' : 'current-password'),
    error, button);
  show(topBar(), h('main', { class: 'wrap narrow stack' },
    h('h2', { class: 'display' }, signup ? 'Join us.' : 'Welcome back.'),
    form,
    h('p', { class: 'small center' }, signup ? 'Already registered? ' : 'New here? ',
      h('a', { href: signup ? '#/login' : '#/signup' }, signup ? 'Log in' : 'Create an account'))));
}

/* ---------- logged in ---------- */

async function homeView() {
  const mine = screen;
  const mapEl = h('div', { class: 'map' });
  const stats = h('div', { class: 'stats' });
  const alerts = h('div', { class: 'stack' });
  const list = h('div', { class: 'stack' }, h('div', { class: 'card skeleton' }), h('div', { class: 'card skeleton' }));
  show(
    topBar(h('a', { class: 'avatar', href: '#/account', 'aria-label': 'Account' }, me.name.trim().charAt(0).toUpperCase())),
    h('main', { class: 'wrap split' },
      mapEl,
      h('section', { class: 'stack' },
        h('div', {}, h('p', { class: 'eyebrow' }, `Hi ${me.name.split(' ')[0]}`), h('h2', { class: 'display' }, 'My tags.')),
        stats,
        window.FindTagApp ? h('button', { class: 'btn dark block', type: 'button', onclick: () => window.FindTagApp.openNearby() },
          ic('radar'), 'Find nearby with Bluetooth') : null,
        alerts, list)),
    dock('home'));
  let view = null, latest = [], fitted = false;

  function drawMap() {
    if (!view) return;
    view.clear();
    const seen = latest.filter(t => t.last);
    seen.forEach(tag => view.pin(tag, tag.last, () => { location.hash = '#/tag/' + tag.id; }));
    if (seen.length && !fitted) {
      fitted = true;
      view.fit(seen.map(t => t.last));
    }
  }
  makeMap(mapEl).then(ready => { view = ready; drawMap(); });

  async function refresh() {
    let tags;
    try { ({ tags } = await api('GET', '/api/tags')); } catch (e) { return toast(e.message); }
    if (mine !== screen) return;
    const attention = tags.filter(t => t.lost || t.outside).length;
    const stat = (icon, number, label, tone = '') => h('div', { class: 'stat ' + tone }, ic(icon), h('b', {}, number), h('span', {}, label));
    stats.replaceChildren(
      stat('tag', tags.length, 'Tags'),
      stat('shield', tags.length - attention, 'All good'),
      stat('bell', attention, 'Alerts', attention ? 'hot' : ''));

    list.replaceChildren(...(tags.length ? tags.map(tag =>
      h('a', { class: 'card tagcard', href: '#/tag/' + tag.id },
        tile(tag.kind),
        h('span', { class: 'info' },
          h('span', { class: 'line' }, h('strong', {}, tag.name), pill(tag)),
          facts(tag)),
        h('span', { class: 'chevron' }, ic('next'))))
      : [h('div', { class: 'card empty' }, tile('other'), h('b', {}, 'No tags yet'),
        h('p', { class: 'muted small' }, 'Register your first tag with the code from its box.'),
        h('a', { class: 'btn', href: '#/add' }, ic('plus'), 'Add a tag'))]));

    alerts.replaceChildren(...tags.filter(t => t.outside).map(t =>
      h('a', { class: 'alert', role: 'alert', href: '#/tag/' + t.id }, ic('alert'), h('span', {}, `${t.name} has left the safe zone`), ic('next'))));
    for (const tag of tags) {
      if (!tag.outside) alerted.delete(tag.id);
      else if (!alerted.has(tag.id)) {
        alerted.add(tag.id);
        if (window.Notification && Notification.permission === 'granted') new Notification(`${tag.name} has left the safe zone`);
      }
    }
    latest = tags;
    drawMap();
  }
  await refresh();
  if (mine === screen) every(5000, refresh);
}

function kindPicker(current, onPick) {
  const buttons = Object.entries(KINDS).map(([kind, [icon, label]]) => h('button', {
    type: 'button',
    'aria-pressed': String(kind === current),
    onclick: event => {
      buttons.forEach(b => b.setAttribute('aria-pressed', 'false'));
      event.currentTarget.setAttribute('aria-pressed', 'true');
      onPick(kind);
    },
  }, h('span', { class: 'tile small-tile ' + kind }, ic(icon)), label));
  return h('div', { class: 'kinds', role: 'group', 'aria-label': 'Type' }, buttons);
}

function addView() {
  let kind = 'dog';
  const code = h('input', {
    class: 'code', required: true, maxLength: 14, placeholder: 'XXXX-XXXX-XXXX', autocomplete: 'off', 'aria-label': 'Tag code',
    oninput: () => { code.value = code.value.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 12).replace(/(.{4})(?=.)/g, '$1-'); },
  });
  const name = h('input', { required: true, maxLength: 40, placeholder: 'Bruno' });
  const button = h('button', { class: 'btn block', type: 'submit' }, ic('check'), 'Register tag');
  const form = h('form', {
    class: 'stack',
    onsubmit: event => {
      event.preventDefault();
      act(button, async () => {
        const { id } = await api('POST', '/api/tags/claim', { code: code.value, name: name.value, kind });
        toast('Tag registered');
        location.hash = '#/tag/' + id;
      });
    },
  },
    section('qr', 'Code', h('p', { class: 'small muted' }, 'It is printed on the card inside the box.'), code),
    section('tag', 'Who is it for?', kindPicker(kind, picked => { kind = picked; }), h('label', {}, 'Name', name)),
    button);
  show(topBar(backLink()),
    h('main', { class: 'wrap narrow stack' }, h('h2', { class: 'display' }, 'New tag.'), form),
    dock('add'));
}

async function tagView(id) {
  const mine = screen;
  show(topBar(backLink()), h('main', { class: 'wrap' }, h('div', { class: 'card skeleton' })), dock('home'));
  let data;
  try { data = await api('GET', '/api/tags/' + id); } catch (e) { toast(e.message); location.hash = '#/home'; return; }
  if (mine !== screen) return;
  let { tag, history } = data;

  const mapEl = h('div', { class: 'map' });
  const summary = h('div', { class: 'card stack summary' });
  const list = h('ul', { class: 'timeline' });
  const panel = h('section', { class: 'stack' }, summary);
  show(topBar(backLink()), h('main', { class: 'wrap split' }, mapEl, panel), dock('home'));
  let view = null;
  let centred = false, drawnAs = '';
  let qrPanel = null;

  function paintMap() {
    if (!view) return;
    const signature = JSON.stringify([tag.zone, tag.lost, tag.outside, tag.last && [tag.last.lat, tag.last.lon, tag.last.accuracy], history.length]);
    if (signature === drawnAs) return; // redrawing an unchanged map would flicker
    drawnAs = signature;
    view.clear();
    if (tag.zone) view.zone(tag.zone);
    const path = history.filter(r => r.accuracy <= 50).slice(0, 60); // rough points would zigzag the line
    if (path.length > 1) view.trail(path);
    if (!tag.last) return;
    if (tag.last.accuracy > 15) view.uncertainty(tag.last);
    view.pin(tag, tag.last);
    // a rough fix is shown from further out, so that the pin and its whole circle are on screen
    const zoom = tag.last.accuracy > 200 ? 15 : tag.last.accuracy > 60 ? 16 : 17;
    if (!centred) { centred = true; view.center(tag.last, zoom); } else view.follow(tag.last); // keeps the user's zoom
  }
  makeMap(mapEl).then(ready => { view = ready; paintMap(); });

  const save = async (changes, message) => {
    await api('PATCH', '/api/tags/' + id, changes);
    toast(message);
    await reload();
  };

  async function reload() {
    const fresh = await api('GET', '/api/tags/' + id);
    if (mine !== screen) return;
    ({ tag, history } = fresh);
    paint();
  }

  function paint() {
    const quick = (icon, label, props) => h(props.href ? 'a' : 'button', { class: 'quick', type: props.href ? null : 'button', ...props },
      h('span', {}, ic(icon)), label);
    summary.replaceChildren(
      h('div', { class: 'who' }, tile(tag.kind, 'big'),
        h('div', { class: 'info' }, h('h2', { class: 'display' }, tag.name), pill(tag))),
      h('div', { class: 'lastseen' },
        h('b', {}, isLive(tag) ? 'Live now' : tag.last ? 'Seen ' + ago(tag.last.time) : 'Not seen yet'),
        tag.last && tag.last.accuracy > 50
          ? h('span', { class: 'small rough' }, `Approximate only: somewhere within ${Math.round(tag.last.accuracy)} m of the pin.`) : null,
        tag.last ? h('span', { class: 'metas' },
          meta('clock', when(tag.last.time)), meta('target', `${Math.round(tag.last.accuracy)} m`),
          tag.battery === null ? null : battery(tag.battery))
          : h('span', { class: 'small muted' }, 'The first location will appear here.')),
      h('div', { class: 'quicks' },
        tag.last ? quick('navigate', 'Directions', {
          href: `https://www.google.com/maps/dir/?api=1&destination=${tag.last.lat},${tag.last.lon}`, target: '_blank', rel: 'noopener',
        }) : null,
        quick('refresh', 'Refresh', { onclick: e => act(e.currentTarget, reload) }),
        tag.owner ? quick('qr', 'QR code', { onclick: () => qrPanel.open() }) : null));

    list.replaceChildren(...(history.length ? history.slice(0, 20).map(r => h('li', {},
      h('span', {}, ic(r.source === 'finder' ? 'user' : r.source === 'phone' ? 'phone' : 'pin')),
      h('div', {}, h('b', {}, when(r.time)), h('small', {}, r.source === 'finder' ? 'Shared by a finder'
        : (r.source === 'phone' ? 'Picked up by a phone · ' : '') + `within ${Math.round(r.accuracy)} m`)),
      h('em', {}, ago(r.time)))) : [h('li', { class: 'muted' }, 'Nothing yet')]));

    paintMap();
  }

  if (tag.owner) qrPanel = qrCard();
  paint();
  panel.append(...(tag.owner ? [lostCard(), zoneCard(), qrPanel.card, familyCard()]
    : [h('p', { class: 'small muted' }, 'Shared with you by the owner.')]),
    section('clock', 'History', list),
    ...(tag.owner ? [settingsCard()] : []));
  every(4000, () => reload().catch(() => {}));

  function lostCard() {
    const phone = h('input', { type: 'tel', value: tag.phone, maxLength: 20, placeholder: '+91 …' });
    const message = h('textarea', { value: tag.message, maxLength: 200, rows: 2, placeholder: 'Friendly, please call me.' });
    const button = h('button', { class: 'btn block', type: 'button' });
    const label = () => {
      button.replaceChildren(ic(tag.lost ? 'check' : 'alert'), tag.lost ? 'Found! Turn off lost mode' : 'Mark as lost');
    };
    label();
    button.onclick = () => act(button, async () => {
      const lost = !tag.lost;
      if (lost && !phone.value.trim()) throw new Error('Add a phone number so a finder can call you');
      await save({ lost, phone: phone.value, message: message.value }, lost ? 'Lost mode is on' : 'Welcome back!');
      label();
    });
    return section('alert', 'Lost mode',
      h('p', { class: 'small muted' }, 'While on, anyone who scans the QR code sees your number and message.'),
      h('label', {}, 'Phone', field('phone', phone)), h('label', {}, 'Message', message), button);
  }

  function zoneCard() {
    const size = h('b', {}, '');
    const range = h('input', { type: 'range', min: 50, max: 2000, step: 50, value: tag.zone ? tag.zone.radius : 200, 'aria-label': 'Safe zone size' });
    const describe = () => { size.textContent = range.value + ' m'; };
    range.oninput = describe;
    describe();
    const set = (point, button) => act(button, () => save({ zone: { lat: point.lat, lon: point.lon, radius: Number(range.value) } }, 'Safe zone saved'));
    return section('shield', 'Safe zone',
      h('p', { class: 'small muted' }, 'Get an alert in the app when the tag is seen outside this circle. Size: ', size),
      range,
      h('div', { class: 'row' },
        h('button', { class: 'btn slim', type: 'button', onclick: e => tag.last ? set(tag.last, e.currentTarget) : toast('No location yet') }, ic('pin'), 'Last spot'),
        h('button', {
          class: 'btn ghost slim', type: 'button',
          onclick: e => {
            const button = e.currentTarget;
            navigator.geolocation.getCurrentPosition(
              p => set({ lat: p.coords.latitude, lon: p.coords.longitude }, button),
              () => toast('Could not read your location'));
          },
        }, ic('target'), 'Where I am'),
        h('button', { class: 'btn ghost slim', type: 'button', onclick: e => act(e.currentTarget, () => save({ zone: null }, 'Safe zone removed')) }, 'Turn off')));
  }

  function qrCard() {
    const url = `${location.origin}/t/${tag.public_id}`;
    const box = h('div', { class: 'qr' });
    const button = h('button', { class: 'btn ghost block', type: 'button' }, ic('qr'), 'Show QR code');
    button.onclick = () => act(button, async () => {
      await loadQr();
      const qr = qrcode(0, 'M');
      qr.addData(url);
      qr.make();
      const cells = qr.getModuleCount(), scale = 8, edge = 2;
      const canvas = h('canvas', { width: (cells + edge * 2) * scale, height: (cells + edge * 2) * scale, 'aria-label': 'QR code' });
      const pen = canvas.getContext('2d');
      pen.fillStyle = '#fff';
      pen.fillRect(0, 0, canvas.width, canvas.height);
      pen.fillStyle = '#141414';
      for (let row = 0; row < cells; row++)
        for (let col = 0; col < cells; col++)
          if (qr.isDark(row, col)) pen.fillRect((col + edge) * scale, (row + edge) * scale, scale, scale);
      box.replaceChildren(canvas, h('a', { class: 'small', href: url, target: '_blank', rel: 'noopener' }, 'Open the finder page'),
        h('button', { class: 'btn slim', type: 'button', onclick: () => window.print() }, ic('print'), 'Print'));
      button.hidden = true;
    });
    const card = section('qr', 'Collar QR',
      h('p', { class: 'small muted' }, 'Stick this on the tag. A finder scans it to reach you, no app needed.'), button, box);
    return { card, open: () => { card.scrollIntoView({ behavior: 'smooth', block: 'center' }); if (!button.hidden) button.click(); } };
  }

  function familyCard() {
    const email = h('input', { type: 'email', placeholder: 'family@example.com', 'aria-label': 'Email to share with' });
    const people = h('ul', { class: 'timeline' });
    const draw = () => people.replaceChildren(...tag.family.map(person => h('li', {},
      h('span', {}, ic('user')),
      h('div', {}, h('b', {}, person.name), h('small', {}, person.email)),
      h('button', {
        class: 'round small-round', type: 'button', 'aria-label': 'Remove ' + person.name,
        onclick: e => act(e.currentTarget, async () => { await api('DELETE', `/api/tags/${id}/family/${person.id}`); await reload(); draw(); }),
      }, ic('trash')))));
    draw();
    const button = h('button', { class: 'btn slim', type: 'button' }, ic('send'), 'Share');
    button.onclick = () => act(button, async () => {
      await api('POST', `/api/tags/${id}/family`, { email: email.value });
      email.value = '';
      await reload();
      draw();
      toast('Shared');
    });
    return section('users', 'Family',
      h('p', { class: 'small muted' }, 'They can see this tag on their own account.'), field('mail', email), button, people);
  }

  function settingsCard() {
    let kind = tag.kind;
    const name = h('input', { value: tag.name, maxLength: 40, 'aria-label': 'Name' });
    return section('sliders', 'Settings',
      name, kindPicker(kind, picked => { kind = picked; }),
      h('button', { class: 'btn dark', type: 'button', onclick: e => act(e.currentTarget, () => save({ name: name.value, kind }, 'Saved')) }, ic('check'), 'Save'),
      h('button', {
        class: 'btn ghost', type: 'button',
        onclick: e => {
          const button = e.currentTarget;
          if (!confirm(`Remove ${tag.name}? Its location history will be deleted.`)) return;
          act(button, async () => { await api('DELETE', '/api/tags/' + id); location.hash = '#/home'; });
        },
      }, ic('trash'), 'Remove this tag'));
  }
}

let qrLoading;
function loadQr() {
  qrLoading ||= new Promise((resolve, reject) => {
    document.head.append(h('script', {
      src: 'https://unpkg.com/qrcode-generator@1.4.4/qrcode.js',
      onload: resolve,
      onerror: () => { qrLoading = null; reject(new Error('The QR code needs an internet connection')); },
    }));
  });
  return qrLoading;
}

function accountView() {
  const row = (icon, title, text, onclick) => h('button', { class: 'menu', type: 'button', onclick },
    h('span', { class: 'badge' }, ic(icon)), h('span', { class: 'info' }, h('b', {}, title), h('small', {}, text)), ic('next'));
  const password = h('input', { type: 'password', autocomplete: 'current-password', placeholder: 'Your password', 'aria-label': 'Password' });
  const erase = h('div', { class: 'card stack', hidden: true },
    h('p', { class: 'small' }, 'This deletes your account, your tags\' location history and your sharing. It cannot be undone.'),
    field('lock', password),
    h('button', {
      class: 'btn block', type: 'button',
      onclick: e => act(e.currentTarget, async () => {
        await api('POST', '/api/me/delete', { password: password.value });
        me = false;
        location.hash = '#/';
        toast('Account deleted');
      }),
    }, ic('trash'), 'Delete my account'));
  show(topBar(backLink()),
    h('main', { class: 'wrap narrow stack' },
      h('h2', { class: 'display' }, 'Account.'),
      h('div', { class: 'card profile' }, h('span', { class: 'avatar large' }, me.name.trim().charAt(0).toUpperCase()),
        h('div', {}, h('b', {}, me.name), h('div', { class: 'muted small' }, me.email))),
      h('div', { class: 'card menu-list' },
        row('bell', 'Alerts', 'Allow alerts on this device', async () => {
          if (!window.Notification) return toast('This browser does not support alerts');
          toast((await Notification.requestPermission()) === 'granted' ? 'Alerts are on while the app is open' : 'Alerts were not allowed');
        }),
        row('shield', 'Privacy', 'What we keep and who sees it', () => { location.href = '/privacy.html'; }),
        row('logout', 'Log out', 'Sign out of this device', e => act(e.currentTarget, async () => {
          await api('POST', '/api/logout');
          me = false;
          location.hash = '#/';
        })),
        row('trash', 'Delete account', 'Remove your data for good', () => { erase.hidden = !erase.hidden; })),
      erase),
    dock('account'));
}

/* ---------- public page a finder sees after scanning the QR code ---------- */

async function foundView(publicId) {
  const main = h('main', { class: 'wrap narrow stack center' }, h('div', { class: 'card skeleton' }));
  show(h('div', { class: 'strip' }, 'Someone is looking for this'), h('header', { class: 'top' }, h('a', { class: 'logo', href: '/' }, BRAND)), main);
  let info;
  try { info = await api('GET', '/api/found/' + encodeURIComponent(publicId)); }
  catch (e) { main.textContent = e.message; return; }
  if (info.unclaimed) {
    main.replaceChildren(tile('other', 'huge'), h('h2', { class: 'display' }, 'Brand new tag.'), h('p', {}, 'Nobody has registered it yet. Is it yours?'),
      h('a', { class: 'btn block', href: '/#/add' }, ic('plus'), 'Register it'));
    return;
  }
  const shareButton = h('button', { class: 'btn dark block', type: 'button' }, ic('send'), 'Send my location to the owner');
  shareButton.onclick = () => {
    if (!confirm('Send your current location to the owner of this tag?')) return;
    shareButton.disabled = true;
    navigator.geolocation.getCurrentPosition(async p => {
      try {
        await api('POST', '/api/found/' + encodeURIComponent(publicId), { lat: p.coords.latitude, lon: p.coords.longitude, accuracy: p.coords.accuracy });
        shareButton.replaceChildren(ic('check'), 'Sent. Thank you!');
      } catch (e) { shareButton.disabled = false; toast(e.message); }
    }, () => { shareButton.disabled = false; toast('Could not read your location. Please allow it and try again.'); }, { enableHighAccuracy: true });
  };
  main.replaceChildren(
    tile(info.kind, 'huge'),
    h('h2', { class: 'display' }, info.lost ? `${info.name} is lost!` : `You found ${info.name}.`),
    info.message ? h('p', { class: 'card' }, info.message) : '',
    info.lost && info.phone ? h('a', { class: 'btn block', href: 'tel:' + info.phone.replace(/ /g, '') }, ic('phone'), 'Call the owner') : '',
    shareButton,
    h('p', { class: 'small muted' }, 'Your location is sent only if you press the button.'));
}

/* ---------- router ---------- */

async function route() {
  screen += 1;
  const mine = screen;
  cleanup.forEach(stop => stop());
  cleanup = [];
  if (location.pathname.startsWith('/t/')) {
    if (location.pathname.length > 3) return foundView(location.pathname.slice(3));
  }
  const [, page, id] = location.hash.split('/');
  if (me === null) {
    try { me = (await api('GET', '/api/me')).user || false; }
    catch (e) { // e.message carries the server's own explanation when there is one
      show(topBar(), h('main', { class: 'wrap narrow stack' }, h('h2', { class: 'display' }, 'Not ready.'), h('p', { class: 'card' }, e.message)));
      return;
    }
    if (mine !== screen) return;
  }
  if (!me) return page === 'login' || page === 'signup' || page === 'add' ? authView(page === 'login' ? 'login' : 'signup') : landing();
  if (page === 'add') return addView();
  if (page === 'tag') return tagView(Number(id));
  if (page === 'account') return accountView();
  return homeView();
}

window.addEventListener('hashchange', route);
route();
