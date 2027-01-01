"""Offline structural checks; does not claim speech accuracy or device behavior."""
import re
import unittest
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
JAVA=ROOT/'app/src/main/java/vn/lbt/assistant'
CPP=ROOT/'app/src/main/cpp/ai_voice.cpp'
class VoiceTests(unittest.TestCase):
    def test_checksums_and_language_routes(self):
        src=(JAVA/'AiSpeech.java').read_text()
        self.assertEqual(len(re.findall(r'(?:VI|MULTI|BASE)_SHA="[0-9a-f]{64}"',src)),3)
        self.assertIn('hash(code).equals(actual.toString())',src)
        languages=re.search(r'LANGUAGES="([^"]+)"',src).group(1).split()
        self.assertTrue({'vi','en','zh','ja','ko'}.issubset(languages))
        self.assertIn('"vi".equals(code)?VI_FILE:MULTI_FILE',src)
    def test_offline_and_direction(self):
        a=(JAVA/'MainActivity.java').read_text()
        n=CPP.read_text()
        self.assertIn('params.translate = false',n)
        self.assertIn('params.language = language.c_str()',n)
        self.assertIn('String from=side==0?left:right,to=side==0?right:left',a)
        self.assertIn('startAiMic(from,to,pack)',a)
        self.assertIn('recognized(text,from,to)',a)
        self.assertIn('else translate(value,from,to,true)',a)
    def test_review_and_fallback(self):
        a=(JAVA/'MainActivity.java').read_text()
        self.assertIn('reviewSpeech)editRecognized',a)
        self.assertIn('quickMic(side,from,to)',a)
        self.assertIn('SpeechRecognizer.createOnDeviceSpeechRecognizer',a)
    def test_native_pcm_cap_and_voice_end(self):
        a=(JAVA/'AiSpeech.java').read_text()
        self.assertIn('16000*25',a)
        self.assertIn('now-lastVoice>1100',a)
        self.assertIn('if(!heard||count<6400)',a)
        self.assertIn('NoiseSuppressor.isAvailable()',a)
if __name__=='__main__':unittest.main(verbosity=2)

