"""Static checks for release resources, run after build.sh."""
import json,re,zipfile,struct,gzip
from pathlib import Path
with zipfile.ZipFile("pyaterka-2.1.1.jar") as z:
 assert z.testzip() is None
 def load(path):return json.loads(z.read(path))
 for p in z.namelist():
  if p.endswith('.json'):load(p)
 def check_texture(path,size):
  b=z.read("assets/pyaterka/textures/"+path+".png")
  assert b[:8]==b'\x89PNG\r\n\x1a\n' and struct.unpack('>II',b[16:24])==size
 products=re.findall('"([a-z0-9_]+)"',Path('src/Products.java').read_text().split('IDS = {')[1].split('}')[0])
 assert len(set(products))==28
 for item in products:
  assert load('assets/pyaterka/models/item/'+item+'.json')['textures']==dict(layer0='pyaterka:item/'+item)
  check_texture("item/"+item,(32,32))
 for k in ['galya','hr','guard','bank','night','granny','buyer0','buyer1','buyer2','buyer3','mguard','mhr','mgalya','chief','dealer','boss']:
  check_texture("entity/"+k,(64,32))
 sets=[s for s in z.namelist() if '/structure_set/' in s and s.endswith('.json')]
 assert len(sets)==1
 shopset=load(sets[0])
 assert {s['structure'] for s in shopset['structures']}=={'pyaterka:market','pyaterka:hyper'}
 p=shopset['placement']
 assert (p['salt'],p['spacing'],p['separation'])==(10387312,34,8)
 limit=int(re.search(r'LIMIT = (\d+)',Path('src/VillageLots.java').read_text())[1])
 assert (p["separation"]+1)*16-2*(limit+12)-1>=39
 for r in [7,9,12]:
  data=gzip.decompress(z.read('data/pyaterka/structure/shop%d.nbt'%r))
  assert b'p5_hr' in data and b'p5_galya' in data
 assert 'ru/p5/mixin/VillageMixin.class' in z.namelist()
 print('OK: 28 items, 16 skins, 3 templates, 1 shared structure set, >=39 blocks.')
 assert load('fabric.mod.json')['version']=='2.1.1'
 for cls in ('Work','Work$State','Resources','Quest','client/QuestHud'):
  assert 'ru/p5/'+cls+'.class' in z.namelist()
 assert 'routes' not in Path('src/Shop.java').read_text()
 print('OK: 2.1.1 server jobs, resource sales and client HUD.')
 for cls in ('Plots','Transit','City','District','Business','Bazaar','Wars','Casino','Incidents','Estate','Extra'):
  assert 'ru/p5/'+cls+'.class' in z.namelist()
 for i in range(20):load(f'data/pyaterka/advancement/city{i}.json')
 def strings(src, start, end):
  content=Path('src/'+src+'.java').read_text().split(start)[1].split(end)[0]
  return ''.join(re.findall(r'"([^"]*)"',content))
 lines=strings('City','String[] sayings = {','};')
 assert lines.count('|')==180
 incidents=strings('Incidents','String[] names =','.split(').split('|')
 assert len(set(incidents))==50
 assert len(re.findall(r'"[^"]+"',Path('src/Business.java').read_text().split('String[] types = {')[1].split('};')[0]))==20
 print('OK: campaign, 20 advancements, 50 named incidents, 20 buyer types and dialogue.')
