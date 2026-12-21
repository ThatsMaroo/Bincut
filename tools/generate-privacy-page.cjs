// Run from the repository root after editing the privacy-*.txt assets.
const fs = require('fs');
const languages = [['ko', '한국어'], ['en', 'English'], ['ja', '日本語'], ['zh', '简体中文'], ['es', 'Español']];
const escape = s => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
function linkify(s) {
  return escape(s).replace(/https:\/\/[^\s。]+/g, url => `<a href="${url}">${url}</a>`);
}
const sections = languages.map(([code, label]) => {
  const paragraphs = fs.readFileSync(`android/app/src/main/assets/privacy-${code}.txt`, 'utf8').trim().split(/\r?\n\s*\r?\n/);
  return `<section id="${code}" lang="${code}"><h1>${escape(paragraphs.shift())}</h1>\n` +
    paragraphs.map(p => `<p>${linkify(p)}</p>`).join('\n') + '\n</section>';
});
const nav = languages.map(([code, label]) => `<a href="#${code}">${label}</a>`).join(' · ');
fs.writeFileSync('docs/privacy.html', `<!doctype html>
<html lang="ko"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>BinCut Privacy Policy</title>
<style>body{font:17px/1.7 system-ui,sans-serif;max-width:760px;margin:40px auto;padding:0 20px;color:#202820}h1{line-height:1.3}a{color:#25652c;overflow-wrap:anywhere}section{border-top:1px solid #ccd5cc;margin-top:32px;padding-top:16px}</style>
</head><body><nav aria-label="Languages">${nav}</nav><main>
${sections.join('\n')}
</main></body></html>
`);
