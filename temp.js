
        let isReportInitialized = false;

        function initReportPage() {
            if (isReportInitialized) return;
            isReportInitialized = true;

            const urlParams = new URLSearchParams(window.location.search);
            const patientId = urlParams.get('id');
            const token = urlParams.get('token');

            const loadingEl = document.getElementById('loading');
            const errorBoxEl = document.getElementById('errorBox');

            if (!patientId) {
                if (loadingEl) loadingEl.classList.add('hidden');
                if (errorBoxEl) {
                    errorBoxEl.classList.remove('hidden');
                    errorBoxEl.innerHTML = `
                        <div class="bg-blue-50 border-2 border-blue-300 p-6 rounded-2xl text-center max-w-md mx-auto space-y-4 shadow-lg no-print">
                            <div class="text-3xl">🔍</div>
                            <h3 class="font-bold text-lg navy-text">SURYA DIAGNOSTICS REPORT LOOKUP</h3>
                            <p class="text-xs text-gray-600">Please enter a Patient ID or Mobile Number to view your lab report:</p>
                            <div class="flex gap-2">
                                <input type="text" id="directReportSearchInput" placeholder="Enter Patient ID or Mobile" class="w-full border-2 border-blue-300 p-2.5 rounded-xl text-xs font-bold text-blue-900 focus:outline-none focus:border-blue-700">
                                <button onclick="searchDirectReport()" class="bg-blue-900 hover:bg-blue-950 text-white font-bold px-5 py-2.5 rounded-xl text-xs shadow transition">Search</button>
                            </div>
                        </div>
                    `;
                }
                return;
            }

            fetchReport(patientId, token);
        }

        function searchDirectReport() {
            const inputEl = document.getElementById('directReportSearchInput');
            const val = inputEl ? inputEl.value.trim() : "";
            if (val) {
                window.location.href = `report.html?id=${encodeURIComponent(val)}&token=fallback_token`;
            } else {
                alert("Please enter a valid Patient ID or Mobile Number!");
            }
        }

        window.addEventListener('DOMContentLoaded', initReportPage);
        window.onload = initReportPage;

        async function fetchReport(id, token) {
            const loadingEl = document.getElementById('loading');
            const errorBoxEl = document.getElementById('errorBox');
            const reportContentEl = document.getElementById('reportContent');

            function showReportData(data) {
                if (loadingEl) {
                    loadingEl.style.display = 'none';
                    loadingEl.classList.add('hidden');
                }
                if (errorBoxEl) {
                    errorBoxEl.style.display = 'none';
                    errorBoxEl.classList.add('hidden');
                }
                if (reportContentEl) {
                    reportContentEl.style.display = 'block';
                    reportContentEl.classList.remove('hidden');
                }
                renderReport(data);
            }

            try {
                // 1. Direct Document Fetch
                let docSnap = await db.collection('reports').doc(String(id)).get();
                let reportData = (docSnap && docSnap.exists) ? docSnap.data() : null;

                // 2. Numeric Patient ID Query Fallback
                if (!reportData) {
                    const numId = Number(id);
                    if (!isNaN(numId)) {
                        const q1 = await db.collection('reports').where('patientId', '==', numId).get();
                        if (q1 && !q1.empty) {
                            reportData = q1.docs[0].data();
                        }
                    }
                }

                // 3. String Patient ID Query Fallback
                if (!reportData) {
                    const q2 = await db.collection('reports').where('patientId', '==', String(id)).get();
                    if (q2 && !q2.empty) {
                        reportData = q2.docs[0].data();
                    }
                }

                if (reportData) {
                    showReportData(reportData);
                } else {
                    if (loadingEl) {
                        loadingEl.style.display = 'none';
                        loadingEl.classList.add('hidden');
                    }
                    if (errorBoxEl) {
                        errorBoxEl.style.display = 'block';
                        errorBoxEl.classList.remove('hidden');
                        errorBoxEl.innerHTML = `<div class="bg-amber-50 border-2 border-amber-300 p-6 rounded-2xl text-center max-w-md mx-auto space-y-3"><p class="font-bold text-base text-amber-900">⚠️ Report #${id} Not Found</p><p class="text-xs text-gray-600">Please verify Patient ID or Mobile Number.</p></div>`;
                    }
                }
            } catch (err) {
                console.error("Fetch Error:", err);
                if (loadingEl) {
                    loadingEl.style.display = 'none';
                    loadingEl.classList.add('hidden');
                }
                if (errorBoxEl) {
                    errorBoxEl.style.display = 'block';
                    errorBoxEl.classList.remove('hidden');
                    errorBoxEl.innerHTML = `<p class="font-bold text-base text-red-700">❌ Error Loading Report: ${err.message}</p>`;
                }
            }
        }

        function promptMobileNumberVerification(data) {
            const modal = document.getElementById('errorBox');
            modal.classList.remove('hidden');
            modal.innerHTML = `
                <div class="bg-white border-2 border-indigo-900 rounded-2xl p-6 text-center max-w-md mx-auto shadow-2xl space-y-4">
                    <div class="text-3xl">🔒</div>
                    <h3 class="font-bold text-lg navy-text uppercase">SECURITY VERIFICATION REQUIRED</h3>
                    <p class="text-xs text-gray-600">URL Security Token mismatched. To view patient report <strong>#${data.patientId} (${data.name})</strong>, please enter the patient's registered Mobile Number:</p>
                    <div class="flex gap-2">
                        <input type="text" id="verifyMobileInput" placeholder="Enter Registered 10-Digit Mobile" class="w-full border-2 border-indigo-300 focus:border-indigo-700 p-2.5 rounded-xl font-bold font-mono text-xs">
                        <button onclick="verifyMobileAccess('${data.mobile}', '${data.patientId}')" class="bg-indigo-900 hover:bg-indigo-950 text-white font-bold px-5 py-2.5 rounded-xl text-xs shadow transition">Verify</button>
                    </div>
                    <p id="verifyErr" class="text-xs text-red-600 font-bold hidden">❌ Incorrect Mobile Number for this patient!</p>
                </div>
            `;
        }

        function openVideoExplainerModal() {
            document.getElementById('videoExplainerModal').classList.remove('hidden');
            if (window.currentReportData) {
                renderCartoonHighlights(window.currentReportData);
            }
        }
        function closeVideoExplainerModal() {
            stopCartoonReportExplanation();
            document.getElementById('videoExplainerModal').classList.add('hidden');
        }

        function renderCartoonHighlights(data) {
            if (!data) return;
            const nameEl = document.getElementById('hologramName');
            const ageEl = document.getElementById('hologramAge');
            if (nameEl) nameEl.innerText = (data.name || 'PATIENT');
            if (ageEl) ageEl.innerText = `(${data.age || '-'}Y / ${data.gender || '-'})`;

            const container = document.getElementById('cartoonReportHighlights');
            if (!container) return;

            let html = '';
            let allNormal = true;

            if (data.tests && Array.isArray(data.tests) && data.tests.length > 0) {
                data.tests.forEach(test => {
                    let testHtml = `<div class="font-bold text-white mb-2 uppercase text-sm border-l-4 border-cyan-400 pl-2 mt-4 bg-slate-800/40 py-1">${test.testName}</div>`;
                    let hasParams = false;

                    if (test.parameters && Array.isArray(test.parameters)) {
                        test.parameters.forEach(p => {
                            const val = p.resultValue || '-';
                            if (val !== '-') {
                                hasParams = true;
                                const status = checkValueStatusForVoice(val, p.referenceRange);

                                let statusBg = "bg-slate-800/50 border-slate-700";
                                let statusBadge = `<span class="text-emerald-400 font-bold bg-emerald-500/10 px-2 py-0.5 rounded text-[10px]">సాధారణం (NORMAL)</span>`;

                                if (status === 'HIGH') {
                                    allNormal = false;
                                    statusBg = "bg-red-900/20 border-red-500/30 shadow-[inset_0_0_15px_rgba(239,68,68,0.1)]";
                                    statusBadge = `<span class="text-red-400 font-bold bg-red-500/10 px-2 py-0.5 rounded text-[10px] animate-pulse">ఎక్కువ (HIGH) ⚠️</span>`;
                                } else if (status === 'LOW') {
                                    allNormal = false;
                                    statusBg = "bg-blue-900/20 border-blue-500/30 shadow-[inset_0_0_15px_rgba(59,130,246,0.1)]";
                                    statusBadge = `<span class="text-blue-400 font-bold bg-blue-500/10 px-2 py-0.5 rounded text-[10px] animate-pulse">తక్కువ (LOW) ⚠️</span>`;
                                }

                                testHtml += `
                                    <div class="flex justify-between items-center p-3 rounded-xl border mb-2 ${statusBg} transition-all">
                                        <div class="flex flex-col">
                                            <span class="text-slate-300 font-medium text-xs mb-1">${p.parameterName}</span>
                                            ${statusBadge}
                                        </div>
                                        <div class="text-right">
                                            <span class="font-mono font-bold text-white text-lg">${val} <span class="text-xs text-slate-400">${p.unit || ''}</span></span>
                                        </div>
                                    </div>
                                `;
                            }
                        });
                    }
                    if (hasParams) html += testHtml;
                });
            } else {
                html += `<div class="text-slate-400 italic p-4 text-center bg-slate-800/50 rounded-xl">No test parameter values recorded.</div>`;
            }

            if (allNormal && html !== '') {
                html += `
                <div class="mt-6 p-4 rounded-2xl bg-gradient-to-r from-emerald-500/20 to-teal-500/20 border border-emerald-500/30 text-center animate-pulse">
                    <span class="text-4xl block mb-2">😊</span>
                    <h4 class="text-emerald-300 font-bold text-lg">అన్నీ నార్మల్. మీరు ఆరోగ్యంగా ఉన్నారు!</h4>
                </div>`;
            }

            container.innerHTML = html;
        }

        function getTeluguSpokenAge(rawAge) {
            if (!rawAge) return "";
            let str = String(rawAge).trim();
            const numMatch = str.match(/\d+/);
            if (!numMatch) return "";
            const num = numMatch[0];

            const lower = str.toLowerCase();
            if (lower.includes('m') || lower.includes('month')) {
                return num + " నెలలు";
            } else if (lower.includes('d') || lower.includes('day')) {
                return num + " రోజులు";
            } else {
                return num + " సంవత్సరాలు";
            }
        }

        // --- AI API KEYS (ముఖ్యమైన గమనిక: ప్రొడక్షన్ లో ఈ కీస్ ను క్లయింట్ సైడ్ పెట్టకూడదు. ఫైర్బేస్ ఫంక్షన్స్ కి మార్చాలి) ---
        const GEMINI_API_KEY = "AQ.Ab8RN6LI06eFLJaCsOSgIgrvNCfx_U6ZOxujypXvQV3IlElC-A";
        const GOOGLE_TTS_API_KEY = "AIzaSyAJ0oB_3Zmaha1TXjhyCzySmIfU7pZA48k";

        let currentAudioObj = null;

        async function playCartoonReportExplanation() {
            const data = window.currentReportData;
            if (!data) {
                alert("Report data not loaded yet.");
                return;
            }

            const title = document.getElementById("cartoonSubtitle");
            const startBtn = document.getElementById("startCartoonExplainerBtn");
            const stopBtn = document.getElementById("stopCartoonExplainerBtn");

            if (title) title.textContent = "⏳ రిపోర్టును విశ్లేషిస్తున్నాము (AI Analysis in progress)...";
            if (startBtn) startBtn.classList.add("hidden");
            if (stopBtn) stopBtn.classList.remove("hidden");

            try {
                // 1. రిపోర్ట్ సారాంశాన్ని టెక్స్ట్ ఫార్మాట్ లో సిద్ధం చేయడం
                let reportSummary = `పేషెంట్ పేరు: ${data.name || 'Unknown'}, వయస్సు: ${data.age || '-'}, లింగం: ${data.gender || '-'}\nపరీక్షా ఫలితాలు:\n`;
                let paramCount = 0;
                if (data.tests && Array.isArray(data.tests)) {
                    data.tests.forEach(test => {
                        if (test.parameters && Array.isArray(test.parameters)) {
                            test.parameters.forEach(p => {
                                const val = p.resultValue || '-';
                                if (val !== '-') {
                                    reportSummary += `- ${p.parameterName}: ${val} ${p.unit || ''} (సాధారణ పరిమితి: ${p.referenceRange})\n`;
                                    paramCount++;
                                }
                            });
                        }
                    });
                }

                if(paramCount === 0) {
                    reportSummary += "రిపోర్ట్ లో ఇంకా ఫలితాలు నమోదు కాలేదు.";
                }

                // 2. Gemini API ని పిలవడం (తెలుగు స్క్రిప్ట్ కోసం)
                const geminiPrompt = `నువ్వు సూర్య డయాగ్నోస్టిక్స్ లో పనిచేసే ఒక ఎక్స్‌పర్ట్ ల్యాబ్ టెక్నీషియన్‌వి. కింది ల్యాబ్ రిపోర్ట్ వివరాలను ఆధారంగా చేసుకుని, పేషెంట్‌కి అర్థమయ్యేలా సింపుల్ తెలుగులో రిపోర్ట్‌ని వివరించు. ఏవి ఎక్కువ ఉన్నాయో, ఏవి తక్కువ ఉన్నాయో చెప్పు. అన్నీ నార్మల్ గా ఉంటే కంగారు పడొద్దు అని చెప్పు. 4-5 వాక్యాల్లో (Short paragraph), కంఫర్టింగ్ టోన్ లో, స్వచ్ఛమైన తెలుగులో (ఇంగ్లీష్ పదాలను కూడా తెలుగు లిపిలో రాస్తూ) స్క్రిప్ట్ రాయు. (ఉదాహరణ: నమస్తే, నేను మీ ల్యాబ్ టెక్నీషియన్ ని...):\n\n${reportSummary}`;

                let teluguScript = "";

                if (GEMINI_API_KEY && GEMINI_API_KEY.startsWith("AIza")) {
                    try {
                        const geminiRes = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=${GEMINI_API_KEY}`, {
                            method: "POST",
                            headers: { "Content-Type": "application/json" },
                            body: JSON.stringify({ contents: [{ parts: [{ text: geminiPrompt }] }] })
                        });
                        const geminiData = await geminiRes.json();
                        if (geminiData.candidates && geminiData.candidates[0]) {
                            teluguScript = geminiData.candidates[0].content.parts[0].text;
                        } else {
                            console.warn("Gemini Error:", geminiData);
                            throw new Error("Gemini AI స్పందించలేదు.");
                        }
                    } catch (gErr) {
                        console.error("Gemini failed, using fallback script:", gErr);
                        teluguScript = ""; // Fallback
                    }
                }

                // Gemini ఫెయిల్ అయినా లేదా కీ తప్పుగా ఉన్నా ఫాల్ బ్యాక్ టెక్స్ట్ వాడతాం
                if (!teluguScript || teluguScript.trim() === "") {
                    let cleanSpokenName = (data.name || 'పేషెంట్').trim().replace(/\b(Mr|Mrs|Miss|Master|Dr)\.?\b/gi, '');
                    let hasAbnormal = false;
                    teluguScript = `నమస్తే! నేను సూర్య డయాగ్నోస్టిక్స్ ల్యాబ్ ఎక్స్‌పర్ట్ ని. ${cleanSpokenName} గారూ, మీ రిపోర్ట్ సిద్ధమైంది. వివరాల కోసం మీ రిపోర్ట్ చెక్ చేసుకోండి. `;

                    if (data.tests && Array.isArray(data.tests)) {
                        data.tests.forEach(test => {
                            if (test.parameters && Array.isArray(test.parameters)) {
                                test.parameters.forEach(p => {
                                    if (p.resultValue !== '-' && checkValueStatusForVoice(p.resultValue, p.referenceRange) !== 'NORMAL') {
                                        hasAbnormal = true;
                                        teluguScript += `మీ ${p.parameterName} రిజల్ట్ ${p.resultValue} వచ్చింది. ఇది సాధారణ పరిమితిలో లేదు. `;
                                    }
                                });
                            }
                        });
                    }
                    if (hasAbnormal) {
                        teluguScript += "దయచేసి మీ డాక్టర్‌ని సంప్రదించండి.";
                    } else {
                        teluguScript += "మీ పరీక్షా ఫలితాలన్నీ నార్మల్‌గా ఉన్నాయి. మీరు ఆరోగ్యంగా ఉన్నారు.";
                    }
                }

                if (title) title.textContent = "🔊 హై-క్వాలిటీ ఆడియో సిద్ధం చేస్తున్నాము (Generating Voice)...";

                // 3. Google Cloud Text-to-Speech API ని పిలవడం (రియలిస్టిక్ ఆడియో కోసం)
                let audioBase64 = null;
                if (GOOGLE_TTS_API_KEY && GOOGLE_TTS_API_KEY.startsWith("AIza")) {
                    try {
                        const ttsRes = await fetch(`https://texttospeech.googleapis.com/v1/text:synthesize?key=${GOOGLE_TTS_API_KEY}`, {
                            method: "POST",
                            headers: { "Content-Type": "application/json" },
                            body: JSON.stringify({
                                input: { text: teluguScript },
                                voice: { languageCode: "te-IN", name: "te-IN-Standard-A" }, // Standard Telugu Female Voice (Supported)
                                audioConfig: { audioEncoding: "MP3", speakingRate: 0.95, pitch: 0 }
                            })
                        });
                        const ttsData = await ttsRes.json();
                        if (ttsData.audioContent) {
                            audioBase64 = ttsData.audioContent;
                        } else {
                            console.warn("Google TTS API Error Response:", ttsData);
                        }
                    } catch (tErr) {
                        console.error("Google TTS Fetch Error, falling back to browser voice:", tErr);
                    }
                }

                // 4. యానిమేషన్ స్టార్ట్ చేసి, ఆడియో ప్లే చేయడం
                startAnimations(teluguScript);

                if (audioBase64) {
                    currentAudioObj = new Audio("data:audio/mp3;base64," + audioBase64);
                    currentAudioObj.onended = stopCartoonReportExplanation;
                    currentAudioObj.onerror = function() {
                        fallbackBrowserVoice(teluguScript);
                    };
                    currentAudioObj.play().catch(function(e) { console.warn(e); fallbackBrowserVoice(teluguScript); });
                } else { fallbackBrowserVoice(teluguScript); }

            } catch (error) {
                console.error("AI Generation Error:", error);
                // అలర్ట్ పాప్‌అప్ వల్ల యూజర్ కి ఇబ్బంది కలగకుండా సైలెంట్‌గా బ్రౌజర్ ఆడియోతో రన్ చేస్తాం
                fallbackBrowserVoice("నమస్తే! నేను మీ ల్యాబ్ టెక్నీషియన్ ని. మీ రిపోర్ట్ సిద్ధమైంది. వివరాల కోసం రిపోర్ట్ చూడండి.");
            }
        }

        function fallbackBrowserVoice(text) {
            if ('speechSynthesis' in window) {
                window.speechSynthesis.cancel();
                const utterance = new SpeechSynthesisUtterance(text);
                utterance.lang = 'te-IN';
                utterance.rate = 0.95;
                utterance.onend = stopCartoonReportExplanation;
                utterance.onerror = stopCartoonReportExplanation;

                const voices = window.speechSynthesis.getVoices() || [];
                let teluguVoice = voices.find(v => (v.lang.includes('te') || v.name.toLowerCase().includes('telugu')));
                if (teluguVoice) utterance.voice = teluguVoice;

                window.speechSynthesis.speak(utterance);
            } else {
                stopCartoonReportExplanation();
            }
        }

        function startAnimations(generatedText) {
            const face = document.getElementById("cartoonDoctorFace");
            const badge = document.getElementById("speakingBadge");
            const vis = document.getElementById("audioVisualizer");
            const title = document.getElementById("cartoonSubtitle");

            if (face) face.classList.add("scale-110", "shadow-[0_0_80px_rgba(16,185,129,0.6)]");
            if (badge) badge.classList.remove("hidden");
            if (vis) vis.classList.remove("hidden");
            if (title) title.textContent = generatedText;
        }

        function stopCartoonReportExplanation() {
            if (currentAudioObj) {
                currentAudioObj.pause();
                currentAudioObj.currentTime = 0;
            }
            if ('speechSynthesis' in window) {
                window.speechSynthesis.cancel();
            }

            const face = document.getElementById("cartoonDoctorFace");
            const badge = document.getElementById("speakingBadge");
            const vis = document.getElementById("audioVisualizer");
            const title = document.getElementById("cartoonSubtitle");
            const startBtn = document.getElementById("startCartoonExplainerBtn");
            const stopBtn = document.getElementById("stopCartoonExplainerBtn");

            if (face) face.classList.remove("scale-110", "shadow-[0_0_80px_rgba(16,185,129,0.6)]");
            if (badge) badge.classList.add("hidden");
            if (vis) vis.classList.add("hidden");
            if (title) title.textContent = "\"నమస్తే! నేను మీ ల్యాబ్ టెక్నీషియన్ ని. మీ రిపోర్ట్‌ని విశ్లేషించి వివరిస్తాను.\"";
            if (startBtn) startBtn.classList.remove("hidden");
            if (stopBtn) stopBtn.classList.add("hidden");
        }

        function verifyMobileAccess(correctMobile, patientId) {
            const inp = document.getElementById('verifyMobileInput').value.trim();
            if (inp && correctMobile && (correctMobile.includes(inp) || inp.includes(correctMobile))) {
                db.collection('reports').doc(patientId).get().then(docSnap => {
                    if (docSnap.exists) {
                        document.getElementById('errorBox').classList.add('hidden');
                        renderReport(docSnap.data());
                    }
                });
            } else {
                document.getElementById('verifyErr').classList.remove('hidden');
            }
        }

        function checkValueStatusForVoice(val, refRange) {
            if (!val || val === "-" || val === "") return "NORMAL";
            const numVal = parseFloat(val);
            if (isNaN(numVal)) {
                if (val.toUpperCase().includes("POSITIVE") || val.includes("1:160") || val.includes("1:320") || val.includes("1:640")) return "HIGH";
                return "NORMAL";
            }
            if (!refRange) return "NORMAL";

            const rangeMatch = refRange.match(/([\d.]+)\s*-\s*([\d.]+)/);
            if (rangeMatch) {
                const min = parseFloat(rangeMatch[1]);
                const max = parseFloat(rangeMatch[2]);
                if (numVal < min) return "LOW";
                if (numVal > max) return "HIGH";
                return "NORMAL";
            }

            const lessThanMatch = refRange.match(/<\s*([\d.]+)/);
            if (lessThanMatch) {
                const limit = parseFloat(lessThanMatch[1]);
                if (numVal > limit) return "HIGH";
                return "NORMAL";
            }

            return "NORMAL";
        }

        function speakReportAudioSummary(data) {
            if (!('speechSynthesis' in window)) {
                alert("Voice synthesis is not supported on this browser.");
                return;
            }

            window.speechSynthesis.cancel();

            let cleanSpokenName = (data.name || 'పేషెంట్').trim();
            cleanSpokenName = cleanSpokenName.replace(/\bMr\.\b|\bMR\b|\bMr\b/g, 'మిస్టర్ ');
            cleanSpokenName = cleanSpokenName.replace(/\bMrs\.\b|\bMRS\b|\bMrs\b/g, 'మిసెస్ ');
            cleanSpokenName = cleanSpokenName.replace(/\bMiss\.\b|\bMISS\b|\bMiss\b/g, 'మిస్ ');
            cleanSpokenName = cleanSpokenName.replace(/\bMaster\.\b|\bMASTER\b|\bMaster\b/g, 'మాస్టర్ ');
            cleanSpokenName = cleanSpokenName.replace(/\bDr\.\b|\bDR\b|\bDr\b/g, 'డాక్టర్ ');

            let spokenSentences = [];
            spokenSentences.push(`నమస్తే ${cleanSpokenName} గారూ, సూర్య డయాగ్నోస్టిక్స్ ప్రొద్దుటూరు నుండి మీ ల్యాబ్ పరీక్షల ఫలితాలు:`);

            let hasAbnormal = false;

            if (data.tests && Array.isArray(data.tests)) {
                data.tests.forEach(test => {
                    if (test.parameters && Array.isArray(test.parameters)) {
                        test.parameters.forEach(p => {
                            const val = p.resultValue || '-';
                            if (val !== '-') {
                                const status = checkValueStatusForVoice(val, p.referenceRange);
                                const unit = p.unit || '';
                                const paramName = p.parameterName || test.testName;

                                if (status === 'HIGH') {
                                    hasAbnormal = true;
                                    spokenSentences.push(`మీ ${paramName} ఫలితం ${val} ${unit} ఉంది. ఇది సాధారణ పరిమితి కంటే ఎక్కువగా ఉంది.`);
                                } else if (status === 'LOW') {
                                    hasAbnormal = true;
                                    spokenSentences.push(`మీ ${paramName} ఫలితం ${val} ${unit} ఉంది. ఇది సాధారణ పరిమితి కంటే తక్కువగా ఉంది.`);
                                } else {
                                    spokenSentences.push(`మీ ${paramName} ${val} ${unit} సాధారణంగా ఉంది.`);
                                }
                            }
                        });
                    }
                });
            }

            if (hasAbnormal) {
                spokenSentences.push("దయచేసి చికిత్స సలహా కోసం మీ వైద్యుడిని లేదా డాక్టర్ గారిని సంప్రదించగలరు.");
            } else {
                spokenSentences.push("మీ ల్యాబ్ పరీక్షల ఫలితాలన్నీ పర్ఫెక్ట్‌గా సాధారణ పరిమితిలోనే ఉన్నాయి.");
            }

            spokenSentences.push("ధన్యవాదాలు.");

            const fullText = spokenSentences.join(" ");

            const utterance = new SpeechSynthesisUtterance(fullText);
            utterance.lang = 'te-IN';
            utterance.rate = 0.88;
            utterance.pitch = 0.82; // Deep Male Doctor Voice Pitch

            const voices = window.speechSynthesis.getVoices();
            const maleTeluguVoice = voices.find(v =>
                (v.lang.includes('te') || v.name.toLowerCase().includes('telugu')) &&
                (v.name.toLowerCase().includes('male') || v.name.toLowerCase().includes('mohan') || v.name.toLowerCase().includes('tem'))
            ) || voices.find(v => v.lang.includes('te') || v.name.toLowerCase().includes('telugu'))
              || voices.find(v => v.name.toLowerCase().includes('male') || v.name.toLowerCase().includes('ravi') || v.name.toLowerCase().includes('david'));

            if (maleTeluguVoice) utterance.voice = maleTeluguVoice;

            window.speechSynthesis.speak(utterance);
        }

        function downloadInstantPdfReport(data) {
            const element = document.getElementById('reportContent');
            if (!element) {
                window.print();
                return;
            }

            const pId = (data && data.patientId) ? data.patientId : 'PDF';
            const opt = {
                margin: [0.2, 0.2, 0.2, 0.2],
                filename: `Surya_Diagnostics_Report_${pId}.pdf`,
                image: { type: 'jpeg', quality: 0.98 },
                html2canvas: { scale: 2, useCORS: true, logging: false },
                jsPDF: { unit: 'in', format: 'a4', orientation: 'portrait' }
            };

            html2pdf().set(opt).from(element).save().then(() => {
                console.log("PDF downloaded instantly!");
            }).catch(e => {
                console.warn("Falling back to print:", e);
                window.print();
            });
        }

        function renderReport(data) {
            window.currentReportData = data;

            const loadingEl = document.getElementById('loading');
            if (loadingEl) loadingEl.classList.add('hidden');

            const errorBoxEl = document.getElementById('errorBox');
            if (errorBoxEl) errorBoxEl.classList.add('hidden');

            const reportContentEl = document.getElementById('reportContent');
            if (reportContentEl) reportContentEl.classList.remove('hidden');

            const voiceBar = document.getElementById('teluguVoiceBar');
            if (voiceBar) voiceBar.classList.remove('hidden');

            const voiceBtn = document.getElementById('playTeluguVoiceBtn');
            if (voiceBtn) {
                voiceBtn.onclick = function() {
                    speakReportAudioSummary(data);
                };
            }

            // Listen for real-time Cloudflare R2 URL updates if not ready yet
            if (!data.pdfDownloadUrl) {
                db.collection('reports').doc(data.patientId.toString()).onSnapshot(doc => {
                    if (doc.exists && doc.data().pdfDownloadUrl) {
                        data.pdfDownloadUrl = doc.data().pdfDownloadUrl;
                    }
                });
            }

            // Set up PDF Download Button
            const pdfBtn = document.getElementById('downloadPdfBtn');
            pdfBtn.classList.remove('opacity-50', 'cursor-not-allowed');
            pdfBtn.removeAttribute('disabled');

            pdfBtn.onclick = function() {
                let r2Url = data.pdfDownloadUrl || `https://surya-pdf-auth.suryadiagnostics-info.workers.dev/download/${data.patientId}`;
                if (r2Url && r2Url.includes('workers.dev') && !r2Url.includes('token=')) {
                    const tok = data.securityToken || 'fallback_token';
                    r2Url = r2Url + (r2Url.includes('?') ? '&token=' : '?token=') + tok;
                }
                window.open(r2Url, '_blank');
            };

            function formatCleanAge(rawAge) {
                if (!rawAge) return "-";
                let clean = String(rawAge).trim();
                clean = clean.replace(/\bY\b|\bYears\b|\byears\b|\by\b/gi, '').trim();
                return clean ? (clean + " Y") : "-";
            }

            document.getElementById('r_patientId').innerText = "#" + data.patientId;
            document.getElementById('r_name').innerText = data.name || "PATIENT";
            document.getElementById('r_age_gender').innerText = `${formatCleanAge(data.age)} / ${data.gender || '-'}`;
            document.getElementById('r_doctor').innerText = data.referringDoctor || "SELF";
            document.getElementById('r_date').innerText = data.updatedAt ? new Date(data.updatedAt).toLocaleString() : new Date().toLocaleString();

            const container = document.getElementById('testsContainer');
            let html = '';

            if (data.tests && Array.isArray(data.tests) && data.tests.length > 0) {
                data.tests.forEach(test => {
                html += `
                    <div class="mb-8 page-break">
                        <h3 class="text-lg font-bold navy-text uppercase border-b border-gray-400 pb-1 mb-4">${test.testName}</h3>
                        <table class="w-full text-left">
                            <thead>
                                <tr class="text-gray-600 text-sm border-b">
                                    <th class="pb-2 w-2/5">Test Description</th>
                                    <th class="pb-2 w-1/5">Result Value</th>
                                    <th class="pb-2 w-1/5">Units</th>
                                    <th class="pb-2 w-1/5">Reference Range</th>
                                </tr>
                            </thead>
                            <tbody>
                `;

                if(!test.parameters || test.parameters.length === 0) {
                     html += `<tr><td colspan="4" class="py-4 text-center text-gray-500">Pending Results</td></tr>`;
                } else {
                    test.parameters.forEach(p => {
                        let resultClass = "font-semibold";
                        let flag = "";

                        // Basic parsing logic to highlight abnormal values
                        try {
                            if(p.resultValue !== '-' && p.referenceRange && p.referenceRange.includes('-')) {
                                let val = parseFloat(p.resultValue.replace(/[^0-9.]/g, ''));
                                let parts = p.referenceRange.split('-');
                                if(parts.length === 2 && !isNaN(val)) {
                                    let min = parseFloat(parts[0].replace(/[^0-9.]/g, ''));
                                    let max = parseFloat(parts[1].replace(/[^0-9.]/g, ''));
                                    if(val < min) { resultClass = "font-bold text-blue-600"; flag = " (Low)"; }
                                    if(val > max) { resultClass = "font-bold text-red-600"; flag = " (High)"; }
                                }
                            }
                        } catch(e) {}

                        html += `
                            <tr class="border-b border-dashed border-gray-200">
                                <td class="py-3 pr-2">${p.parameterName}</td>
                                <td class="py-3 pr-2 ${resultClass}">${p.resultValue} <span class="text-xs">${flag}</span></td>
                                <td class="py-3 pr-2 text-sm text-gray-700">${p.unit}</td>
                                <td class="py-3 text-sm text-gray-600 whitespace-pre-line">${p.referenceRange}</td>
                            </tr>
                        `;
                    });
                }
                html += `</tbody></table></div>`;
            });
            } else {
                html = `<p class="text-center text-gray-500 py-6 font-semibold">No test details recorded for this report.</p>`;
            }

            container.innerHTML = html;
        }
    