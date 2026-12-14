"""One 64x32 base atlas per character. Cuboids use biped UVs plus the spare top-right area."""
import struct,zlib

def png(rows):
 def block(key,data):
  return struct.pack('>I',len(data))+key+data+struct.pack('>I',zlib.crc32(key+data))
 return (b'\x89PNG\r\n\x1a\n'+block(b'IHDR',struct.pack('>2I5B',64,32,8,2,0,0,0))+
         block(b'IDAT',zlib.compress(b''.join(b'\0'+bytes.fromhex(''.join(row)) for row in rows),9))+block(b'IEND',b''))

def tint(c,f):
 return ''.join('%02x'%min(255,round(int(c[i:i+2],16)*f)) for i in [0,2,4])

def skins():
 for key,skin,hair,shirt,pants,accent in [
  ('mhr','e7a26e','51251c','a61632','28283b','ffefea'),
  ('mguard','c98c61','33252a','491e36','1e2635','fff3bc'),
  ('mgalya','f7bd83','5b2a1c','a81832','521329','ffffff'),
  ('chief','efb47a','352514','283455','101834','eeaf33'),
  ('boss','dfa07c','262034','791831','241829','f9c337'),
  ('dealer','de9963','582414','202433','1a2233','f5f6ef'),
  ('hr','f6b58a','693423','11794e','253542','f9eabb'),
  ('galya','f7b487','9b4024','df263a','283548','70dc59'),
  ('night','b2b099','481e23','9f1127','241827','f43132'),
  ('bank','e9ac7e','57362e','143659','27354e','32dbef'),
  ('granny','e9b18f','dad0c9','8a498c','554865','f4c664'),
  ('guard','c98c61','33252a','202e46','1e2635','f0bb58'),
  ('buyer0','e6a47b','643929','2189a9','284c75','ffda75'),
  ('buyer1','ab704f','2c1924','f4ad3f','32425f','a14b30'),
  ('buyer2','fac69a','ce813f','7445aa','303450','4ddbd3'),
  ('buyer3','d3a177','443532','328265','57443e','fff0c1')]:
  a=[['282332']*64 for _ in range(32)]
  def fill(x,y,w,h,c):
   assert x>=0 and y>=0 and x+w<=64 and y+h<=32
   for row in a[y:y+h]:row[x:x+w]=[c]*w
  def dot(x,y,c):fill(x,y,1,1,c)
  ink='30212a';white='fffaeb';red='b43346';night=key=='night'
  fill(0,0,32,16,hair)
  fill(8,8,8,8,skin)
  for x in (4,17):fill(x,12,3,3,skin)
  for x in (10,14,22,25,29):fill(x,8,1,3 if x<16 else 7,tint(hair,1.14))
  fill(8,8,8,2,hair);fill(8,10,2,1,hair);dot(15,10,hair)
  for x in (9,13):
   fill(x,11,2,1,tint(hair,.8))
   fill(x,12,2,1,white);dot(x+int(x==9),12,ink)
   if key in ['hr','galya','granny','buyer1']:dot(x+int(x==13),13,tint(skin,.88))
  fill(11,14,2,1,'b3484e' if key in ['hr','galya','buyer1'] else tint(skin,.72))
  if key in ('hr','granny'):
   for x in (8,13):
    fill(x,11,3,1,ink);fill(x,13,3,1,ink)
   fill(11,12,2,1,ink);dot(8,12,ink);dot(15,12,ink)
   fill(32,0,14,7,hair);fill(32,5,14,1,accent)
  if key=='hr':
   fill(48,0,14,9,'795339');fill(49,2,6,6,'fff2cb');fill(51,1,2,2,'a0b7bc')
   for y in (4,6):fill(50,y,4,1,'5b777d')
  if key=='buyer1':fill(32,0,20,10,hair)
  if key in ('galya','night','guard','buyer2'):
   cap=shirt if key!='buyer2' else accent
   fill(0,0,32,11,cap);fill(0,10,32,1,tint(cap,.72));fill(32,0,22,4,cap)
   fill(32,6,20,10,hair)
   fill(11,8,2,2,white);dot(12,8,accent)
  if key=='guard':
   fill(8,12,8,1,'101722');fill(10,14,4,1,hair)
  if night:
   for x in [9,13]:
    fill(x-1,11,4,2,'291225');dot(x+int(x==9),12,'ff293b');dot(x,11,'c11830')
   fill(9,14,6,2,ink)
   for x in [9,11,13,14]:dot(x,14,white)
   fill(52,0,12,6,tint(skin,.82))
   for x in (54,56,60,62):fill(x,4,1,2,'6a1525')
  # Right leg, body and arm. Left limbs use mirrored UVs.
  fill(0,16,16,16,pants);fill(0,30,16,2,ink);fill(0,31,16,1,tint(ink,.7))
  fill(4,20,1,10,tint(pants,1.18));fill(4,28,4,1,tint(pants,.88))
  fill(16,16,24,16,shirt);fill(16,30,24,2,tint(shirt,.74))
  fill(40,16,16,16,shirt);fill(40,28,16,4,skin)
  fill(40,27,16,1,accent);fill(40,31,16,1,tint(skin,.88))
  fill(20,20,1,10,tint(shirt,.85));fill(27,20,1,10,tint(shirt,.85))
  fill(22,20,4,1,skin);fill(23,21,2,1,skin)
  if key in ('hr','bank','guard'):
   for i in range(4):fill(21+i//2,20+i,6-2*(i//2),1,white)
   fill(23,20,2,6,accent);fill(23,26,2,4,tint(shirt,.68))
   fill(25,24,3,2,white);fill(25,24,3,1,accent)
   for y in [26,28]:dot(24,y,accent)
   fill(16,30,24,2,pants);fill(23,30,2,1,'c5a868')
   if key=='guard':fill(44,22,4,2,accent)
  elif key in ('galya','night'):
   fill(40,25,16,7,skin);fill(40,24,16,1,accent)
   fill(16,28,24,4,tint(shirt,.72));fill(16,28,24,1,accent)
   for x in [21,26]:fill(x,20,1,8,tint(shirt,.66))
   for y,line in enumerate(['111','100','111','001','111']):
    for j,c in enumerate(line):
     if c=='1':
      dot(22+j,22+y,white);dot(34+j,22+y,white)
   dot(25,22,accent)
  elif key=='granny':
   fill(16,20,24,2,accent);fill(21,22,2,5,accent)
   for x in (19,25,31,37):
    for y in (23,28):dot(x,y,'f2b3c3')
  else:
   if key in ('buyer0','buyer2'):
    fill(16,23,24,2,accent);fill(40,23,16,2,accent)
   else:
    fill(23,22,2,8,tint(shirt,.76));fill(25,23,2,2,accent)
   fill(22,27,4,2,tint(shirt,.84))
  if key.startswith('m'):
   for x in range(5):
    for y in range(5):
     if x in (0,4) or y==min(x,4-x):dot(21+x,23+y,'ffffff')
  if key in ['chief','boss']:
   fill(22,20,4,8,white);fill(23,21,2,7,accent)
   fill(8,11,8,2,ink);fill(24,24,3,1,accent)
   if key=='boss':fill(32,0,32,14,'deb447');fill(32,3,32,2,'a82439')
  if key=='dealer':
   for i in [41,43,45]:fill(i,21,1,7,white)
   fill(8,11,8,2,ink)
  yield key,png(a)
