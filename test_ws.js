const WebSocket = require('ws');
const fs = require('fs');

const wssUrl = 'wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1?TrustedClientToken=6A5AA1D4EA664E28A97EE363800881A0';
const ws = new WebSocket(wssUrl, {
    headers: {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36 Edg/130.0.0.0',
        'Origin': 'chrome-extension://jdiccldimpdaibhpobmhopngfohicbgf'
    }
});

const audioChunks = [];

ws.on('open', () => {
    console.log('Connected!');
    const configMsg = 'Path: speech.config\r\nContent-Type: application/json; charset=utf-8\r\n\r\n{"context":{"synthesis":{"audio":{"metadataoptions":{"sentenceBoundaryEnabled":"false","wordBoundaryEnabled":"false"},"outputFormat":"audio-24khz-48kbitrate-mono-mp3"}}}}\r\n';
    ws.send(configMsg);

    const ssmlMsg = 'Path: ssml\r\nX-RequestId: 123456789\r\nContent-Type: application/ssml+xml\r\n\r\n<speak version="1.0" xmlns="http://www.w3.org/2001/10/synthesis" xml:lang="te-IN"><voice name="te-IN-ShrutiNeural"><prosody rate="0%" pitch="0Hz">నమస్తే! నేను మీ ల్యాబ్ టెక్నీషియన్ ని. సూర్య డయాగ్నోస్టిక్స్ కి స్వాగతం.</prosody></voice></speak>';
    ws.send(ssmlMsg);
});

ws.on('message', (data, isBinary) => {
    if (isBinary) {
        const headerLen = data.readUInt16BE(0);
        const audioData = data.slice(2 + headerLen);
        audioChunks.push(audioData);
    } else {
        const str = data.toString();
        if (str.includes('turn.end')) {
            ws.close();
            const finalBuf = Buffer.concat(audioChunks);
            console.log('Success! Final Audio Size:', finalBuf.length, 'bytes');
            fs.writeFileSync('edge_test_result.mp3', finalBuf);
        }
    }
});

ws.on('error', (err) => {
    console.error('Error:', err);
});
