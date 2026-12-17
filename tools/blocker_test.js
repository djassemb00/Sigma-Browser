const fs = require('fs');
let listener = null;
global.browser = {
  webRequest: {
    onBeforeRequest: {
      addListener: (fn, filter, opts) => { listener = fn; }
    }
  }
};
const src = fs.readFileSync('core/engine/src/main/assets/blocker/background.js', 'utf8');
eval(src);
if (!listener) { console.error('FAIL: listener not registered'); process.exit(1); }
const cases = [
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
console.log(failed === 0 ? 'ALL BLOCKER CASES PASS' : failed + ' failures');
process.exit(failed === 0 ? 0 : 1);
