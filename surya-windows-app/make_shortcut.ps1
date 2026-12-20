$WshShell = New-Object -ComObject WScript.Shell
$Shortcut = $WshShell.CreateShortcut([System.IO.Path]::Combine([System.Environment]::GetFolderPath("Desktop"), "Surya Diagnostics LIS.lnk"))
$Shortcut.TargetPath = "C:\Users\mhnci\AndroidStudioProjects\SuryaDiagnostics\surya-windows-app\dist\Surya Diagnostics LIS-win32-x64\Surya Diagnostics LIS.exe"
$Shortcut.WorkingDirectory = "C:\Users\mhnci\AndroidStudioProjects\SuryaDiagnostics\surya-windows-app\dist\Surya Diagnostics LIS-win32-x64"
$Shortcut.Description = "Surya Diagnostics LIS - Universal Machine Gateway"
$Shortcut.Save()
Write-Host "Shortcut created on Desktop successfully!"
