const fs = require('fs');

function updateFile(filePath) {
    let content = fs.readFileSync(filePath, 'utf8');

    // Add formatBillNo function if not present
    if (!content.includes('function formatBillNo(')) {
        const helperCode = `
        function formatBillNo(data) {
            if (!data) return "91330001";
            if (data.billNo && !data.billNo.startsWith("OBP")) return data.billNo;
            const pId = Number(data.patientId) || 0;
            if (pId >= 91330001) return String(pId);
            if (pId >= 63830001) return String(91330000 + (pId - 63830000));
            return String(91330000 + pId);
        }
        `;
        content = content.replace('function formatCleanAge(', helperCode + '\n        function formatCleanAge(');
    }

    // Replace OBP billNo assignments with formatBillNo
    content = content.replace(/const billNo = "OBP" \+ String\(data\.patientId\)\.padStart\(6, '0'\);/g, 'const billNo = formatBillNo(data);');
    content = content.replace(/const billNo = "OBP" \+ String\(data\.patientId\)\.padStart\(6, "0"\);/g, 'const billNo = formatBillNo(data);');

    // Replace starting id 63830001
    content = content.replace(/let id = selectedOldPatient \? parseInt\(selectedOldPatient\.patientId, 10\) : 63830001;/g, 'let id = selectedOldPatient ? parseInt(selectedOldPatient.patientId, 10) : 91330001;');
    content = content.replace(/if \(lastId && !isNaN\(lastId\)\) id = parseInt\(lastId\) \+ 1;/g, 'if (lastId && !isNaN(lastId)) id = Math.max(91330001, parseInt(lastId) + 1);');

    fs.writeFileSync(filePath, content);
    console.log('Updated ' + filePath);
}

updateFile('doctor-web-portal/public/admin.html');
updateFile('surya-windows-app/admin.html');
updateFile('doctor-web-portal/public/patient.html');
