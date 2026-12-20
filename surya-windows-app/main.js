const { app, BrowserWindow, ipcMain } = require('electron');
const path = require('path');

app.setName("Surya Diagnostics LIS");

let mainWindow;

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1280,
    height: 800,
    icon: path.join(__dirname, 'favicon.png'),
    title: "Surya Diagnostics LIS - Universal Machine Gateway",
    webPreferences: {
      nodeIntegration: true,
      contextIsolation: false, // Enables hardware serial port access & native functions
    },
    autoHideMenuBar: true
  });

  // Hybrid Live-Cloud & Offline Fallback Loader:
  // Tries to load the live Cloud Web Portal for instant automatic updates across all branches.
  // If offline, seamlessly falls back to local admin.html file!
  const liveCloudUrl = 'https://suryadiagnostics-b490e.web.app/admin.html';

  mainWindow.loadURL(liveCloudUrl).catch(() => {
    console.log("Offline detected. Falling back to local admin.html...");
    mainWindow.loadFile(path.join(__dirname, 'admin.html'));
  });

  // Handle navigation errors / offline drops gracefully
  mainWindow.webContents.on('did-fail-load', () => {
    mainWindow.loadFile(path.join(__dirname, 'admin.html'));
  });
}

app.whenReady().then(() => {
  createWindow();

  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) {
      createWindow();
    }
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') {
    app.quit();
  }
});

// IPC communication for future RS232 connections
ipcMain.handle('connect-serial-port', async (event, portPath, baudRate) => {
  console.log(`Connecting to ${portPath} at ${baudRate} bps...`);
  return { success: true, message: `Connected to ${portPath} successfully!` };
});
