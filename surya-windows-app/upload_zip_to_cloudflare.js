const fs = require('fs');
const https = require('https');
const crypto = require('crypto');

const zipPath = 'C:\\Users\\mhnci\\Desktop\\Surya_Diagnostics_LIS_Windows_Software.zip';
const workerUrl = 'surya-pdf-auth.suryadiagnostics-info.workers.dev';
const uploadSecret = 'SuryaAdmin@2026_SecureKey';

const tokenHash = crypto.createHash('sha256').update('windows-software-zip').digest('hex');

console.log('Uploading ZIP Software with Token Hash to Cloudflare R2...');

const fileStats = fs.statSync(zipPath);
const fileSizeInBytes = fileStats.size;

const options = {
  hostname: workerUrl,
  port: 443,
  path: '/upload/windows-software-zip',
  method: 'PUT',
  headers: {
    'X-Auth-Key': uploadSecret,
    'X-Token-Hash': tokenHash,
    'Content-Type': 'application/zip',
    'Content-Length': fileSizeInBytes,
    'User-Agent': 'Mozilla/5.0 (Android; SuryaDiagnostics App)'
  }
};

const req = https.request(options, (res) => {
  console.log(`Cloudflare Status Code: ${res.statusCode}`);
  let responseData = '';
  res.on('data', (chunk) => { responseData += chunk; });
  res.on('end', () => {
    console.log('Cloudflare Response:', responseData);
    console.log('SUCCESS! Direct Download URL: https://surya-pdf-auth.suryadiagnostics-info.workers.dev/download/windows-software-zip?token=windows-software-zip');
  });
});

req.on('error', (e) => {
  console.error('Upload Error:', e);
});

const fileStream = fs.createReadStream(zipPath);
fileStream.pipe(req);
