import os,struct as s,gzip,json
def file(path,obj):
 path='build/'+path;os.makedirs(os.path.dirname(path),exist_ok=True)
 if isinstance(obj,bytes):open(path,'wb').write(obj)
 else:json.dump(obj,open(path,'w'),ensure_ascii=False,indent=2)
file('fabric.mod.json',dict(schemaVersion=1,id='pyaterka',version='2.1.1',mixins=['pyaterka.mixins.json'],name='Пятёрочка • Война за район',environment='*',entrypoints=dict(main=['ru.p5.Shop'],client=['ru.p5.client.Client']),depends={'fabricloader':'>=0.16.0','fabric-api':'*','minecraft':'1.21.1','java':'>=21'}))
file('pyaterka.mixins.json',{'required':True,'package':'ru.p5.mixin','compatibilityLevel':'JAVA_21','mixins':['VillageMixin'],'client':['ItemMixin','RendererMixin','DispatchMixin'],'injectors':{'defaultRequire':1}})
base='data/pyaterka/'
file(base+'dimension/backrooms.json',{'type':'minecraft:overworld','generator':{'type':'minecraft:flat','settings':{'biome':'minecraft:the_void','lakes':False,'features':False,'structure_overrides':[],'layers':[{'block':'minecraft:bedrock','height':1}]}}})
def num(i):return s.pack('>i',i)
def string(t):
 b=t.encode();return s.pack('>H',len(b))+b
def kind(x):return {str:8,int:3,float:6,list:9,dict:10,bytes:1}[type(x)]
def enc(x):
 if type(x)==dict:return b''.join(bytes([kind(v)])+string(k)+enc(v) for k,v in x.items())+b'\0'
 if type(x)==list:return bytes([kind(x[0]) if x else 0])+num(len(x))+b''.join(map(enc,x))
 if type(x)==str:return string(x)
 if type(x)==float:return s.pack('>d',x)
 if type(x)==bytes:return x
 return num(x)
def store(n):
 palette=[];blocks={};entities=[]
 def put(x,y,z,name):
  p=dict(Name='minecraft:'+name)
  if p not in palette:palette.append(p)
  blocks[x,y,z]=dict(pos=[x+n,y,z+n],state=palette.index(p))
 def sign(x,y,z,text):
  entities.append(dict(pos=[x+n+.5,float(y),z+n+.5],blockPos=[x+n,int(y),z+n],nbt=dict(id="minecraft:text_display",text=json.dumps(dict(text=text,bold=True),ensure_ascii=False),billboard="center",alignment="center",background=1073741824,line_width=240)))
 def npc(x,z,name,tag='buyer',job='nitwit',kind='villager'):
  data=dict(id='minecraft:'+kind,Tags=['p5',tag]+(['p5_galya'] if name.startswith('Галя') else []),CustomName=json.dumps({'text':name},ensure_ascii=False),CustomNameVisible=b'\1',PersistenceRequired=b'\1',NoAI=b'\1',Invulnerable=b'\1',Silent=b'\1',VillagerData=dict(type='minecraft:plains',profession='minecraft:'+job,level=1))
  entities.append(dict(pos=[x+n+.5,1.,z+n+.5],blockPos=[x+n,1,z+n],nbt=data))
 for x in range(-n,n+1):
  for z in range(-n,n+1):
   for y in range(8):
    wall=max(abs(x),abs(z))==n
    b='air'
    if y==0:b='smooth_stone' if (x+z)%2 else 'polished_diorite'
    elif y==7:b='sea_lantern' if x%4==0 and z%4==0 else 'white_concrete'
    elif wall:
     b='red_concrete' if y==6 else 'lime_concrete' if y==5 else 'white_concrete'
     if z==n and y<=4:b='air' if abs(x)<=1 else 'glass'
     if z==n and abs(x)<=2 and y>=3:b='red_concrete'
    put(x,y,z,b)
 for i,line in enumerate(['111','100','111','001','111']):
  for j,c in enumerate(line):
   if c=='1':put(j-1,7-i,n,'sea_lantern')
 for x in range(4-n,n-2,4):
  if abs(x)<2:continue
  for z in range(4-n,2):
   if n==12 and x>=4 and z<=-5:continue
   for y in [1,2]:put(x,y,z,['melon','hay_block','bookshelf','pumpkin','dried_kelp_block','honeycomb_block'][(x+z+y)%6])
   put(x,3,z,'smooth_stone_slab')
 for x in range(2-n,n-1,4):
  if abs(x)<2:continue
  put(x,1,n-3,'red_concrete');put(x,2,n-3,'daylight_detector')
  put(x+1,1,n-3,'quartz_block')
 put(0,1,-n+1,'green_concrete');put(0,2,-n+1,'black_concrete')
 put(n-1,1,2,'yellow_concrete');put(n-1,2,2,'black_concrete')
 put(1-n,1,2,'blue_glazed_terracotta');put(1-n,2,2,'lectern')
 put(0,0,0,'pearlescent_froglight')
 put(2,1,-n+1,'barrel')
 sign(0,3.3,1-n,'§aZ-БАНК  §f•  БАНКОМАТ')
 sign(n-1,3.3,2,'§eСамообслуживание')
 sign(1-n,3.6,2,'§aПриём на работу  •  ПКМ')
 sign(2,2.3,1-n,'Склад')
 sign(2-n,3.2,n-3,'§cКасса №1')
 sign(0,3.2,n-1,'§aПЯТЁРОЧКА  §f•  /p5')
 npc(0,0,'Пятёрочка','center'+str(n),kind='marker')
 npc(1-n,3,'Марина • Отдел кадров','p5_hr','librarian')
 npc(0,-n+2,'Бабушка • Как снять пенсию?','granny','cleric')
 npc(1,-n+2,'Бабушка • Я за вами','granny','farmer')
 npc(n-2,n-1,'Охрана','staff','armorer')
 npc(2-n,n-2,'Галя • Касса №1','staff','butcher')
 # Bend the queue towards the other registers, keeping the HR desk accessible.
 for i in range(n-1):
  turn=max(0,n-9)
  x=3-n+max(0,i-turn)
  z=n-4-min(i,turn)
  npc(x,z,'Покупатель №'+str(i+1),'buyer',['farmer','fisherman','cartographer','toolsmith'][i%4])
 for x,z in [(2-n,3),(2-n,n-2),(n-2,n-1),(0,2-n)]+([(8,-10)] if n==12 else []):
  put(x,7,z,'sea_lantern')
 if n==12:
  sign(8,3.8,-8,'§bZ-БАНК  §f•  ПКМ по Олегу')
  for x in range(4,12):
   for z in range(-11,-4):put(x,0,z,'cyan_concrete')
   if x!=6:
    put(x,1,-5,'cyan_concrete');put(x,2,-5,'glass_pane')
  for z in range(-11,-4):
   for y in range(1,5):put(4,y,z,'light_blue_stained_glass')
  for x in range(7,11):put(x,1,-9,'quartz_block')
  put(8,1,-9,'light_blue_concrete');npc(8,-10,'Олег • Z-Банк','bank','cartographer')
  for x in [5,10]:put(x,1,-7,'blue_concrete')
 obj=dict(DataVersion=3955,size=[n*2+1,8,n*2+1],palette=palette,blocks=list(blocks.values()),entities=entities)
 file(base+'structure/shop%d.nbt'%n,gzip.compress(b'\x0a\0\0'+enc(obj)))
for n in [7,9,12]:store(n)
for name,ns in [('market',[7,9]),('hyper',[12])]:
 file(base+'worldgen/template_pool/'+name+'.json',dict(name='pyaterka:'+name,fallback='minecraft:empty',elements=[dict(weight=1,element=dict(element_type='minecraft:single_pool_element',location='pyaterka:shop%d'%n,processors='minecraft:empty',projection='rigid')) for n in ns]))
 file(base+'worldgen/structure/'+name+'.json',dict(type='minecraft:jigsaw',biomes=['minecraft:'+b for b in ['plains','sunflower_plains','savanna','meadow','taiga','snowy_plains','desert','snowy_taiga','savanna_plateau']],step='surface_structures',spawn_overrides={},terrain_adaptation='beard_thin',start_pool='pyaterka:'+name,size=1,start_height={'absolute':0},project_start_to_heightmap='WORLD_SURFACE_WG',max_distance_from_center=80,use_expansion_hack=False))
# One weighted set on the vanilla village grid. VillageLots validates every actual start.
file(base+'worldgen/structure_set/shops.json',dict(structures=[dict(structure='pyaterka:market',weight=2),dict(structure='pyaterka:hyper',weight=1)],placement=dict(type='minecraft:random_spread',spacing=34,separation=8,salt=10387312)))
for name,title,description,icon in [
 ('visit','Я только за хлебом','Зайти в Пятёрочку','bread'),
 ('work','Галя, отмена!','Получить зарплату','emerald'),
 ('help','Социальный работник','Помочь десяти бабушкам','paper'),
 ('night','Уровень −5','Попасть в ночной магазин','clock'),
 ('escape','Следующий покупатель','Выбраться от Гали','black_dye'),
 ('owner','Легенда района','Купить франшизу','gold_ingot'),
 ('network','Владелец сети','Выполнить общий контракт трёх магазинов с управляющими','beacon')]:
 a=dict(display=dict(icon=dict(id='minecraft:'+icon),title=title,description=description,frame='challenge' if name in ['escape','network'] else 'task',hidden=name in ['escape','night']),criteria=dict(done=dict(trigger='minecraft:impossible')))
 if name=='visit':a['display']['background']='minecraft:textures/gui/advancements/backgrounds/stone.png'
 else:a['parent']='pyaterka:'+('night' if name=='escape' else 'owner' if name=='network' else 'visit')
 file(base+'advancement/'+name+'.json',a)
for name in ['market','hyper']:
 file(base+'tags/worldgen/structure/'+name+'.json',dict(values=['pyaterka:'+name]))

from pathlib import Path
from uniforms import skins
for png in Path('art/items').glob('*.png'):
 file('assets/pyaterka/textures/item/'+png.name,png.read_bytes())
 file('assets/pyaterka/models/item/'+png.stem+'.json',dict(parent='minecraft:item/generated',textures=dict(layer0='pyaterka:item/'+png.stem)))
for key,png in skins():
 file('assets/pyaterka/textures/entity/'+key+'.png',png)

# City achievements, player-specific rewards are granted by the server.
milestones=[
 ("Добро пожаловать на район","Оказаться в микрорайоне","map"),
 ("Галя, у нас отмена!","Закрыть смену кассира","gold_nugget"),
 ("Пережил пенсионный день","Обслужить пенсионеров","bread"),
 ("Купил пакет за 100 000 рублей","Купить легендарный пакет","leather"),
 ("Монополист","Объединить сети","emerald_block"),
 ("Уволен в первый рабочий день","Уйти до первой зарплаты","red_bed"),
 ("Съел просрочку и выжил","Пережить испорченный обед","rotten_flesh"),
 ("Магнит больше не притягивает","Победить за Пятёрочку","iron_ingot"),
 ("В районе остался только один","Выиграть последнюю смену","gold_block"),
 ("Первый миллион","Накопить миллион","gold_ingot"),
 ("Господин директор","Закрыть смену директора","golden_helmet"),
 ("Квартирный вопрос","Купить жильё","oak_door"),
 ("Ипотека на 30 лет","Купить дорогую квартиру","red_bed"),
 ("Олигарх","Накопить десять миллионов","diamond_block"),
 ("Свой среди чужих","Переманить пять покупателей","cookie"),
 ("Победитель регионального директора","Выдержать пять волн","shield"),
 ("Легенда микрорайона","Занять 70% рынка","bell"),
 ("Король розничной торговли","Контролировать три филиала","chest"),
 ("Последняя смена","Победить босса после эвакуации","clock"),
 ("Торговая империя","Завершить сюжет","beacon")]
for i,(title,desc,icon) in enumerate(milestones):
 a=dict(display=dict(icon=dict(id='minecraft:'+icon),title=title,description=desc,frame='challenge' if i in (4,8,15,19) else 'task',hidden=False),criteria=dict(done=dict(trigger='minecraft:impossible')))
 if i==0:a['display']['background']='minecraft:textures/gui/advancements/backgrounds/stone.png'
 else:a['parent']='pyaterka:city'+str(max(0,i-4))
 file(base+'advancement/city'+str(i)+'.json',a)
from cityicons import icons
for item,pixels in icons():
 file('assets/pyaterka/textures/item/'+item+'.png',pixels)
 file('assets/pyaterka/models/item/'+item+'.json',dict(parent='minecraft:item/generated',textures=dict(layer0='pyaterka:item/'+item)))
