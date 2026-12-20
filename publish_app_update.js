const fs = require('fs');
const path = require('path');
const https = require('https');
const crypto = require('crypto');
const { execSync } = require('child_process');

console.log('🚀 STARTING SURYA DIAGNOSTICS APK RELEASE & PUBLISH PIPELINE...');

// 1. Read & Increment version in app/build.gradle.kts
const gradlePath = path.join(__dirname, 'app', 'build.gradle.kts');
let gradleContent = fs.readFileSync(gradlePath, 'utf8');

const versionCodeMatch = gradleContent.match(/versionCode\s*=\s*(\d+)/);
if (!versionCodeMatch) {
    console.error('❌ Could not find versionCode in build.gradle.kts');
    process.exit(1);
}

const currentVersionCode = parseInt(versionCodeMatch[1], 10);
const newVersionCode = currentVersionCode + 1;
const newVersionName = `1.${newVersionCode - 1}`;

console.log(`📌 Bumping Version: ${currentVersionCode} ➔ ${newVersionCode} (Version Name: ${newVersionName})`);

gradleContent = gradleContent.replace(/versionCode\s*=\s*\d+/, `versionCode = ${newVersionCode}`);
gradleContent = gradleContent.replace(/versionName\s*=\s*"[^"]+"/, `versionName = "${newVersionName}"`);
fs.writeFileSync(gradlePath, gradleContent, 'utf8');

// 2. Build APKs using Gradle
console.log('🔨 Building APKs via Gradle (admin & phlebotomist)...');
try {
    const env = { ...process.env, JAVA_HOME: 'C:\\Program Files\\Android\\Android Studio\\jbr' };
    execSync('.\\gradlew.bat app:assembleAdminDebug app:assemblePhlebotomistDebug', { stdio: 'inherit', cwd: __dirname, env });
} catch (e) {
    console.error('❌ Gradle build failed!');
    process.exit(1);
}

// 3. Upload APKs to Cloudflare Worker R2 Storage
const adminApkSource = path.join(__dirname, 'app', 'build', 'outputs', 'apk', 'admin', 'debug', 'app-admin-debug.apk');
const phlebApkSource = path.join(__dirname, 'app', 'build', 'outputs', 'apk', 'phlebotomist', 'debug', 'app-phlebotomist-debug.apk');

function uploadApkToCloudflare(filePath, fileName) {
    return new Promise((resolve, reject) => {
        if (!fs.existsSync(filePath)) {
            console.warn(`⚠️ File not found: ${filePath}`);
            return resolve(false);
        }
        const fileStats = fs.statSync(filePath);
        const tokenHash = crypto.createHash('sha256').update(fileName).digest('hex');
        console.log(`☁️ Uploading ${fileName} (${(fileStats.size / 1024 / 1024).toFixed(1)} MB) to Cloudflare Storage...`);

        const req = https.request({
            hostname: 'surya-pdf-auth.suryadiagnostics-info.workers.dev',
            port: 443,
            path: `/upload/${fileName}`,
            method: 'PUT',
            headers: {
                'X-Auth-Key': 'SuryaAdmin@2026_SecureKey',
                'X-Token-Hash': tokenHash,
                'Content-Type': 'application/vnd.android.package-archive',
                'Content-Length': fileStats.size
            }
        }, (res) => {
            let body = '';
            res.on('data', chunk => body += chunk);
            res.on('end', () => {
                if (res.statusCode >= 200 && res.statusCode < 300) {
                    console.log(`✅ Uploaded ${fileName} to Cloudflare R2!`);
                    resolve(true);
                } else {
                    console.error(`❌ Failed uploading ${fileName}: HTTP ${res.statusCode}`, body);
                    resolve(false);
                }
            });
        });
        req.on('error', (err) => {
            console.error(`❌ Upload error for ${fileName}:`, err.message);
            resolve(false);
        });
        fs.createReadStream(filePath).pipe(req);
    });
}

async function publishPipeline() {
    await uploadApkToCloudflare(adminApkSource, 'Surya_Admin_Mobile.apk');
    await uploadApkToCloudflare(phlebApkSource, 'Surya_Phlebotomist_Mobile.apk');

    // 4. Update Firestore system_config/app_update_info via REST API
    console.log('☁️ Updating Firebase Firestore Version Config...');
    const firestoreData = JSON.stringify({
        fields: {
            latestVersionCode: { integerValue: newVersionCode },
            latestVersionName: { stringValue: newVersionName },
            releaseNotes: { stringValue: `Version ${newVersionName}: UMR & Visit ID separation, patient visit history, and PDF View updates!` },
            updateUrl: { stringValue: 'https://suryadiagnostics-b490e.web.app/download-app' },
            updatedAt: { integerValue: Date.now() }
        }
    });

    const req = https.request({
        hostname: 'firestore.googleapis.com',
        path: '/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/system_config/app_update_info?updateMask.fieldPaths=latestVersionCode&updateMask.fieldPaths=latestVersionName&updateMask.fieldPaths=releaseNotes&updateMask.fieldPaths=updateUrl&updateMask.fieldPaths=updatedAt',
        method: 'PATCH',
        headers: {
            'Content-Type': 'application/json',
            'Content-Length': Buffer.byteLength(firestoreData)
        }
    }, (res) => {
        let body = '';
        res.on('data', chunk => body += chunk);
        res.on('end', () => {
            console.log('✅ Firestore Update Response:', res.statusCode === 200 ? 'SUCCESS' : body);

            // 5. Deploy to Firebase Hosting
            console.log('🌐 Deploying updated website to Firebase Hosting...');
            try {
                execSync('firebase deploy --only hosting', { stdio: 'inherit', cwd: path.join(__dirname, 'doctor-web-portal') });
                console.log('🎉 ALL DONE! NEW APK VERSION PUBLISHED SUCCESSFULLY!');
            } catch (err) {
                console.error('❌ Firebase deploy failed:', err.message);
            }
        });
    });

    req.on('error', (e) => {
        console.error('❌ Error updating Firestore:', e);
    });

    req.write(firestoreData);
    req.end();
}

publishPipeline();
