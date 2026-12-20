const fs = require('fs');
const https = require('https');
const crypto = require('crypto');

const apkPath = 'C:\\Users\\mhnci\\AndroidStudioProjects\\SuryaDiagnostics\\doctor-web-portal\\public\\downloads\\Surya_Diagnostics_LIS_Mobile.apk';
const workerUrl = 'surya-pdf-auth.suryadiagnostics-info.workers.dev';
const uploadSecret = 'SuryaAdmin@2026_SecureKey';

const tokenHash = crypto.createHash('sha256').update('mobile-app-apk').digest('hex');

console.log('Uploading 92MB APK with Token Hash to Cloudflare R2...');

const fileStats = fs.statSync(apkPath);
const fileSizeInBytes = fileStats.size;

const options = {
  hostname: workerUrl,
  port: 443,
  path: '/upload/mobile-app-apk',
  method: 'PUT',
  headers: {
    'X-Auth-Key': uploadSecret,
    'X-Token-Hash': tokenHash,
    'Content-Type': 'application/vnd.android.package-archive',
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
    console.log('SUCCESS! Direct Download URL: https://surya-pdf-auth.suryadiagnostics-info.workers.dev/download/mobile-app-apk?token=mobile-app-apk');
  });
});

req.on('error', (e) => {
  console.error('Upload Error:', e);
});

const fileStream = fs.createReadStream(apkPath);
fileStream.pipe(req);
