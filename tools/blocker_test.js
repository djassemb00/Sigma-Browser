const fs = require('fs');
let listener = null;
let nativeReply = { dataSaver: false };
// Answers to `{type: "hosts"}`: the app owns the downloaded list.
let nativeHostsReply = { version: 0, hosts: [] };
let nativeCalls = 0;
global.browser = {
  webRequest: {
    onBeforeRequest: {
      addListener: (fn, filter, opts) => { listener = fn; }
    }
  },
  runtime: {
    // Stands in for the app's WebExtension.MessageDelegate.
    sendNativeMessage: (app, msg) => {
      nativeCalls++;
      if (app !== 'sigma') throw new Error('wrong native app id: ' + app);
      return Promise.resolve(msg && msg.type === 'hosts' ? nativeHostsReply : nativeReply);
    }
  }
};
// BLOCKER_JS lets the importer's selftest run these same cases against a
// rewritten copy instead of the file in the repository.
const target = process.env.BLOCKER_JS || 'core/engine/src/main/assets/blocker/background.js';
const src = fs.readFileSync(target, 'utf8');
eval(src);
if (!listener) { console.error('FAIL: listener not registered'); process.exit(1); }
const cases = [
  // An imported host, asserted only when the importer's selftest asks for it.
  ...(process.env.BLOCKER_EXTRA_HOST ? [[`https://${process.env.BLOCKER_EXTRA_HOST}/x.js`, true]] : []),
  ['https://www.google-analytics.com/analytics.js', true],
  ['https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js', true],
  ['https://ads.doubleclick.net/pixel', true],
  ['https://connect.facebook.net/en_US/fbevents.js', true],
  ['https://cdn.taboola.com/libtrc/x.js', true],
  ['https://example.com/app.js', false],
  ['https://notdoubleclick.net/x.js', false],
  ['https://mydoubleclick.net.evil.com/x.js', false],
  ['https://securepubads.g.doubleclick.net/tag/js/gpt.js', true]
];
let failed = 0;
for (const [url, expected] of cases) {
  const res = listener({ url });
  const blocked = res && res.cancel === true;
  if (blocked !== expected) { failed++; console.log('FAIL', url, 'expected', expected, 'got', blocked); }
  else console.log('ok  ', blocked ? 'BLOCK' : 'allow', url);
}
// --- data saver: images blocked only when the app says so ---------------
const manifest = JSON.parse(
  fs.readFileSync('core/engine/src/main/assets/blocker/manifest.json', 'utf8')
);
if (!manifest.permissions.includes('nativeMessaging')) {
  failed++;
  console.log('FAIL manifest is missing nativeMessaging permission');
}

const tick = () => new Promise((resolve) => setTimeout(resolve, 0));

async function dataSaverCases() {
  // The extension learns the flag on a top-level navigation, not per request.
  nativeReply = { dataSaver: true };
  listener({ url: 'https://example.com/', type: 'main_frame' });
  await tick();
  await tick();

  let res = listener({ url: 'https://example.com/photo.jpg', type: 'image' });
  const blockedImage = !!(res && res.cancel);
  if (!blockedImage) { failed++; console.log('FAIL data saver did not block an image'); }
  else console.log('ok   BLOCK image while data saver is on');

  res = listener({ url: 'https://example.com/app.js', type: 'script' });
  const blockedScript = !!(res && res.cancel);
  if (blockedScript) { failed++; console.log('FAIL data saver blocked a script'); }
  else console.log('ok   allow script while data saver is on');

  // Ad hosts stay blocked whatever the data saver says.
  res = listener({ url: 'https://pagead2.googlesyndication.com/x.png', type: 'image' });
  if (!(res && res.cancel)) { failed++; console.log('FAIL ad host allowed with data saver on'); }

  // Media and scripts are separate opt-in layers: images on does not imply them.
  nativeReply = { dataSaver: true, media: true, scripts: true };
  listener({ url: 'https://example.com/', type: 'main_frame' });
  await tick();
  await tick();

  res = listener({ url: 'https://example.com/clip.mp4', type: 'media' });
  if (!(res && res.cancel)) { failed++; console.log('FAIL media not blocked when asked'); }
  else console.log('ok   BLOCK media when the layer is on');

  res = listener({ url: 'https://example.com/app.js', type: 'script' });
  if (!(res && res.cancel)) { failed++; console.log('FAIL script not blocked when asked'); }
  else console.log('ok   BLOCK script when the layer is on');

  // Turning the master switch off must bring everything back, even if the
  // sub-switches were left on.
  nativeReply = { dataSaver: false, media: true, scripts: true };
  listener({ url: 'https://example.com/', type: 'main_frame' });
  await tick();
  await tick();

  res = listener({ url: 'https://example.com/clip.mp4', type: 'media' });
  if (res && res.cancel) { failed++; console.log('FAIL media blocked while data saver is off'); }
  else console.log('ok   allow media while data saver is off');

  nativeReply = { dataSaver: false };
  listener({ url: 'https://example.com/', type: 'main_frame' });
  await tick();
  await tick();

  res = listener({ url: 'https://example.com/photo.jpg', type: 'image' });
  if (res && res.cancel) { failed++; console.log('FAIL image blocked while data saver is off'); }
  else console.log('ok   allow image while data saver is off');

  if (nativeCalls < 2) { failed++; console.log('FAIL extension never asked the app for the flag'); }
  else console.log('ok   asked the app for the flag (' + nativeCalls + ' calls)');

  await downloadedHostsCases();

  console.log(failed === 0 ? 'ALL BLOCKER CASES PASS' : failed + ' failures');
  process.exit(failed === 0 ? 0 : 1);
}

/**
 * Downloaded rules (docs/BLOCKLIST_AR.md): the app validates and signs the list,
 * the extension only applies it — and still re-sanitises every entry.
 */
async function downloadedHostsCases() {
  const check = (url, expected, label) => {
    const res = listener({ url });
    const blocked = !!(res && res.cancel);
    if (blocked !== expected) {
      failed++;
      console.log('FAIL', label, '·', url, 'expected', expected, 'got', blocked);
    } else {
      console.log('ok  ', blocked ? 'BLOCK' : 'allow', label, '·', url);
    }
  };

  nativeHostsReply = {
    version: 7,
    // Mixed case, a URL, a number and an empty string: the extension must keep
    // only real host names.
    hosts: ['ads.example', 'Tracker.Example', 'https://evil.example/x', 42, ''],
  };
  refreshHosts();
  await tick();
  await tick();

  check('https://ads.example/banner.js', true, 'downloaded rule blocks');
  check('https://sub.tracker.example/pixel.gif', true, 'downloaded rule, subdomain, lower-cased');
  check('https://www.google-analytics.com/analytics.js', true, 'bundled rule survives the merge');
  check('https://news.example/app.js', false, 'unrelated host stays allowed');
  check('https://notads.example/x.js', false, 'a suffix match is not a rule');
  check('https://evil.example/x', false, 'a URL sent as a rule is ignored');

  // An empty list must remove the downloaded rules, not freeze them in place.
  nativeHostsReply = { version: 8, hosts: [] };
  refreshHosts();
  await tick();
  await tick();
  check('https://ads.example/banner.js', false, 'an empty list drops the downloaded rules');
  check('https://www.google-analytics.com/analytics.js', true, 'bundled rules survive an empty reply');

  // A dotless host is not a domain and must be dropped.
  nativeHostsReply = { version: 9, hosts: ['nodot', 'bad-.example', 'ok.example'] };
  refreshHosts();
  await tick();
  await tick();
  check('https://ok.example/x', true, 'a valid entry in a messy reply still applies');
  check('https://nodot/x', false, 'a dotless host is not a rule');
  check('https://sub.bad-.example/x', false, 'a label starting or ending with a dash is not a rule');

  // Before any answer arrives, a top-level navigation retries the request.
  hostsVersion = 0;
  nativeHostsReply = { version: 10, hosts: ['late.example'] };
  listener({ url: 'https://news.example/', type: 'main_frame' });
  await tick();
  await tick();
  check('https://late.example/x', true, 'a navigation retries while no answer has arrived');
}

dataSaverCases().catch((error) => {
  console.log('FAIL data saver cases threw: ' + error);
  process.exit(1);
});
