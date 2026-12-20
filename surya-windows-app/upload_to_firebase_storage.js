const fs = require('fs');
const https = require('https');

async function uploadFile(filePath, remoteName, contentType) {
  return new Promise((resolve, reject) => {
    const fileSize = fs.statSync(filePath).size;
    const encodedName = encodeURIComponent(remoteName);
    const options = {
      hostname: 'firebasestorage.googleapis.com',
      port: 443,
      path: `/v0/b/suryadiagnostics-b490e.appspot.com/o?name=${encodedName}&uploadType=media`,
      method: 'POST',
      headers: {
        'Content-Type': contentType,
        'Content-Length': fileSize
      }
    };

    console.log(`Uploading ${remoteName} (${(fileSize/1024/1024).toFixed(1)} MB) to Firebase Storage...`);

    const req = https.request(options, (res) => {
      let data = '';
      res.on('data', chunk => { data += chunk; });
      res.on('end', () => {
        if (res.statusCode >= 200 && res.statusCode < 300) {
          try {
            const parsed = JSON.parse(data);
            const downloadToken = parsed.downloadTokens || '';
            const downloadUrl = `https://firebasestorage.googleapis.com/v0/b/suryadiagnostics-b490e.appspot.com/o/${encodedName}?alt=media&token=${downloadToken}`;
            console.log(`✅ Upload SUCCESS for ${remoteName}!`);
            console.log(`Download URL: ${downloadUrl}`);
            resolve(downloadUrl);
          } catch(e) {
            resolve(`https://firebasestorage.googleapis.com/v0/b/suryadiagnostics-b490e.appspot.com/o/${encodedName}?alt=media`);
          }
        } else {
          reject(new Error(`HTTP ${res.statusCode}: ${data}`));
        }
      });
    });

    req.on('error', reject);
    fs.createReadStream(filePath).pipe(req);
  });
}

async function run() {
  try {
    const apkPath = 'C:\\Users\\mhnci\\AndroidStudioProjects\\SuryaDiagnostics\\app\\build\\outputs\\apk\\debug\\app-debug.apk';
    const zipPath = 'C:\\Users\\mhnci\\Desktop\\Surya_Diagnostics_LIS_Windows_Software.zip';

    const apkUrl = await uploadFile(apkPath, 'downloads/Surya_Diagnostics_LIS_Mobile.apk', 'application/vnd.android.package-archive');
    const zipUrl = await uploadFile(zipPath, 'downloads/Surya_Diagnostics_LIS_Windows_Software.zip', 'application/zip');

    console.log('\n================ FINAL DOWNLOAD URLS ================');
    console.log('APK_URL=' + apkUrl);
    console.log('ZIP_URL=' + zipUrl);
  } catch(e) {
    console.error('Upload Failed:', e);
  }
}

run();
