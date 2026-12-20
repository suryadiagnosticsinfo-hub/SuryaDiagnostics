const { downloadArtifact } = require('@electron/get');
const extract = require('extract-zip');
const fs = require('fs');
const path = require('path');

async function run() {
  const version = '33.4.11';
  console.log('Downloading Electron binary v' + version + '...');
  const zipPath = await downloadArtifact({
    version: version,
    artifactName: 'electron',
    platform: 'win32',
    arch: 'x64'
  });
  console.log('Zip downloaded to:', zipPath);
  console.log('Extracting to dist...');
  const distPath = path.join(__dirname, 'node_modules', 'electron', 'dist');
  await extract(zipPath, { dir: distPath });
  fs.writeFileSync(path.join(__dirname, 'node_modules', 'electron', 'path.txt'), 'electron.exe');
  console.log('SUCCESS! Electron installed and path.txt created!');
}

run().catch(err => {
  console.error('Extraction failed:', err);
});
