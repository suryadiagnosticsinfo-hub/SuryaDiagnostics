const fs = require('fs');
const content = fs.readFileSync('doctor-web-portal/public/report.html', 'utf8');
const scripts = content.match(/<script>([\s\S]*?)<\/script>/g);
if (scripts) {
  scripts.forEach((s, i) => {
    const code = s.replace(/<script>/, '').replace(/<\/script>/, '');
    try {
      new Function(code);
      console.log('Script ' + i + ' OK');
    } catch(e) {
      console.log('Script ' + i + ' ERROR: ' + e.message);
    }
  });
}