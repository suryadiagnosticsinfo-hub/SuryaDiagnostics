        async function executePatientBillPdfPrint(patientIdStr, paymentMode = "CASH") {
            const data = (loadedReportsMap && loadedReportsMap[patientIdStr]) || currentEditingData;
            if (!data) {
                alert("Please select a patient to generate Bill!");
                return;
            }

            const billNo = "OBP" + String(data.patientId).padStart(6, '0');
            const umrNo = "P-MR" + String(data.patientId).padStart(6, '0');
            const now = new Date(data.registeredAt || Date.now());
            const dateStr = now.toLocaleDateString() + " " + now.toLocaleTimeString([], {hour: '2-digit', minute:'2-digit'});

            let totalAmount = data.subtotalAmount || 0;
            let testRows = '';

            if (data.tests && data.tests.length > 0) {
                data.tests.forEach((t, idx) => {
                    const price = t.testPrice || STANDARD_TEST_PRICES[t.testName] || 250;
                    if (!data.subtotalAmount) totalAmount += price;
                    const deptGroup = getServiceGroupForTest(t.testName);

                    testRows += `
                        <tr style="border-bottom: 1px solid #e2e8f0; font-size: 11px;">
                            <td style="padding: 8px; text-align: center;">${idx + 1}</td>
                            <td style="padding: 8px; font-weight: bold; color: #0f172a;">${t.testName}</td>
                            <td style="padding: 8px; color: #475569;">${deptGroup}</td>
                            <td style="padding: 8px; text-align: right; font-weight: bold; color: #0f172a;">₹ ${price.toFixed(2)}</td>
                        </tr>
                    `;
                });
            } else {
                alert("No tests found for this patient to generate Bill!");
                return;
            }

            const discount = data.discountAmount || 0;
            const netAmount = data.netAmount || Math.max(0, totalAmount - discount);
            const paidAmount = (data.paidAmount !== undefined) ? data.paidAmount : netAmount;
            const dueAmount = (data.dueAmount !== undefined) ? data.dueAmount : Math.max(0, netAmount - paidAmount);

            const container = document.createElement('div');
            container.style.padding = '20px';
            container.style.fontFamily = 'Arial, sans-serif';
            container.style.color = '#1e293b';

            container.innerHTML = `
                <div style="display: flex; justify-content: space-between; align-items: center; border-bottom: 3px solid #123B67; padding-bottom: 10px; margin-bottom: 15px;">
                    <div>
                        <h2 style="margin:0; color:#123B67; font-size:22px; font-weight:bold;">SURYA DIAGNOSTICS</h2>
                        <p style="margin:2px 0; color:#64748b; font-size:12px; font-weight:bold;">PATIENT BILLING & CASH RECEIPT</p>
                        <p style="margin:0; color:#94a3b8; font-size:10px;">Location: PRODDATUR </p>
                    </div>
                    <div style="text-align: right;">
                        <span style="background:#166534; color:white; font-size:11px; font-weight:bold; padding:4px 8px; border-radius:4px;">PAID RECEIPT</span>
                    </div>
                </div>

                <table style="width: 100%; margin-bottom: 15px; border-collapse: collapse; font-size: 11px; background: #f8fafc; border: 1px solid #cbd5e1; border-radius: 6px;">
                    <tr>
                        <td style="padding: 8px;"><strong>Bill No :</strong> <span style="font-family: monospace; color:#1e3a8a; font-weight:bold;">${billNo}</span></td>
                        <td style="padding: 8px;"><strong>Bill Date :</strong> ${dateStr}</td>
                        <td style="padding: 8px;"><strong>Payment Mode :</strong> CASH / PhonePe UPI</td>
                    </tr>
                    <tr>
                        <td style="padding: 8px;"><strong>UMR No :</strong> ${umrNo}</td>
                        <td style="padding: 8px;"><strong>Patient Name :</strong> <strong>${data.name}</strong></td>
                        <td style="padding: 8px;"><strong>Age / Gender :</strong> ${data.age}Y / ${data.gender}</td>
                    </tr>
                    <tr>
                        <td style="padding: 8px;"><strong>Mobile :</strong> ${data.mobile || '-'}</td>
                        <td style="padding: 8px;" colspan="2"><strong>Referred By Doctor :</strong> ${data.referringDoctor || 'SELF'}</td>
                    </tr>
                </table>

                <table style="width: 100%; border-collapse: collapse; margin-bottom: 20px;">
                    <thead>
                        <tr style="background: #123B67; color: white; font-size: 11px; text-align: left;">
                            <th style="padding: 8px; text-align: center;">S.No</th>
                            <th style="padding: 8px;">Test Description</th>
                            <th style="padding: 8px;">Department</th>
                            <th style="padding: 8px; text-align: right;">Standard Fee</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${testRows}
                    </tbody>
                </table>

                <div style="display: flex; justify-content: flex-end; margin-bottom: 25px;">
                    <table style="width: 280px; font-size: 11px; border-collapse: collapse; border: 1px solid #cbd5e1; background: #f8fafc; padding: 10px; border-radius: 6px;">
                        <tr>
                            <td style="padding: 4px 8px;">Subtotal Amount:</td>
                            <td style="padding: 4px 8px; text-align: right; font-weight: bold;">₹ ${totalAmount}.00</td>
                        </tr>
                        <tr>
                            <td style="padding: 4px 8px; color: #dc2626;">Discount:</td>
                            <td style="padding: 4px 8px; text-align: right; color: #dc2626; font-weight: bold;">- ₹ ${discount}.00</td>
                        </tr>
                        <tr style="border-top: 2px solid #123B67; font-size: 13px; font-weight: bold; color: #123B67;">
                            <td style="padding: 6px 8px;">Total Net Payable:</td>
                            <td style="padding: 6px 8px; text-align: right;">₹ ${netAmount}.00</td>
                        </tr>
                        <tr style="font-size: 11px; color: #166534; font-weight: bold;">
                            <td style="padding: 4px 8px;">Amount Received:</td>
                            <td style="padding: 4px 8px; text-align: right;">₹ ${paidAmount}.00</td>
                        </tr>
                        <tr style="font-size: 11px; color: #64748b;">
                            <td style="padding: 4px 8px;">Balance Due:</td>
                            <td style="padding: 4px 8px; text-align: right;">₹ ${dueAmount}.00</td>
                        </tr>
                    </table>
                </div>

                <div style="margin-top: 30px; display: flex; justify-content: space-between; align-items: flex-end; font-size: 11px;">
                    <div>
                        <p style="margin: 0; color: #64748b; font-style: italic;">*** Computer Generated Official Cash Receipt ***</p>
                        <p style="margin: 3px 0 0 0; color: #94a3b8; font-size: 10px;">Surya Diagnostics • PRODDATUR</p>
                    </div>
                    <div style="text-align: center;">
                        <p style="border-top: 1.5px solid #123B67; padding-top: 4px; margin: 0; font-weight: bold; color: #123B67;">Billing Cashier / Accountant Sign</p>
                    </div>
                </div>
            `;

            document.body.appendChild(container);

            try {
                await html2pdf().set({
                    margin: 8,
                    filename: `Patient_Bill_${billNo}.pdf`,
                    image: { type: 'jpeg', quality: 0.98 },
                    html2canvas: { scale: 2, useCORS: true },
                    jsPDF: { unit: 'mm', format: 'a4', orientation: 'portrait' }
                }).from(container).save();
            } catch (e) {
                console.error("Bill PDF generation error:", e);
                alert("Error generating Bill PDF: " + e.message);
            } finally {
                if (document.body.contains(container)) {
                    document.body.removeChild(container);
                }
            }
        }