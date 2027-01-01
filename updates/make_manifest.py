"""Generate the manifest after hosting places.json at your HTTPS URL."""
import hashlib,pathlib,json,sys
if len(sys.argv)!=4:
 raise SystemExit('Usage: python make_manifest.py VERSION HTTPS_URL PATH_TO_PLACES_JSON')
version=int(sys.argv[1]);url=sys.argv[2];path=pathlib.Path(sys.argv[3])
assert version>1 and url.startswith('https://')
data=path.read_bytes(); json.loads(data)
print(json.dumps({'version':version,'places_url':url,'sha256':hashlib.sha256(data).hexdigest()},indent=2))
