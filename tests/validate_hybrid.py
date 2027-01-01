"""Source-level checks for the hybrid routing and local inference changes."""
import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
JAVA=ROOT/'app/src/main/java/vn/lbt/assistant'
A=(JAVA/'MainActivity.java').read_text()
B=(JAVA/'AiSpeech.java').read_text()
N=(ROOT/'app/src/main/cpp/ai_voice.cpp').read_text()
class HybridTests(unittest.TestCase):
    def test_network_permission_and_validated_connectivity(self):
        self.assertIn('NET_CAPABILITY_VALIDATED',A)
        self.assertIn('networkSpeechAllowed',A)
        self.assertIn('if(!networkSpeechAllowed||!hasInternet()',A)
        self.assertIn('SpeechRecognizer.createSpeechRecognizer(this)',A)
        self.assertIn('r.startListening(speechIntent(from,false))',A)
        self.assertIn('SpeechRecognizer.createOnDeviceSpeechRecognizer(this)',A)
    def test_fallback_not_remote(self):
        self.assertIn('localMic(side,from,to,fallbackMode)',A)
        self.assertIn('handler.postDelayed(fallback,5500)',A)
        self.assertIn('if(!hasInternet()){fallback.run();return;}',A)
        self.assertIn('startAiMic(from,to,pack)',A)
    def test_bounded_caches_and_base_model(self):
        self.assertIn('while(translators.size()>=2)',A)
        self.assertIn('trim_cache(limit-1)',N)
        self.assertIn('std::clamp(cache_limit,1,2)',N)
        self.assertIn('nativePrepare(file(context,packCode)',B)
        self.assertIn('BASE_SHA="422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898"',B)
        self.assertIn('nativeDecode(file(context,packCode)',B)
if __name__=='__main__':unittest.main(verbosity=2)
