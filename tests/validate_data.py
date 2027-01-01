import pathlib, json, unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/assets'
class DataTests(unittest.TestCase):
 def test_phrases(self):
  p=json.loads((ROOT/'phrases.json').read_text())
  self.assertGreaterEqual(len(p),30)
  for r in p:
   for c in ('vi','en','zh','ja','ko','category'):
    self.assertTrue(r[c].strip())
  self.assertEqual(len({r['vi'] for r in p}),len(p))
  self.assertEqual({r['category'] for r in p},{'cafe','food','travel','shopping','help'})
 def test_destinations(self):
  p=json.loads((ROOT/'places.json').read_text())
  self.assertGreaterEqual(len(p),15)
  for r in p:
   for c in ('vi','en','region','regionEn','descVi','descEn','tipsVi','tipsEn','source'):
    self.assertTrue(r[c].strip())
   self.assertTrue(r['source'].startswith('https://'))
  self.assertEqual(len({r['vi'] for r in p}),len(p))
if __name__=='__main__':unittest.main(verbosity=2)
