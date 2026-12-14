# Pixel silhouettes at the inventory scale, expanded to the 32px item atlas.
import struct,zlib
def icons():
 shapes=[
 ('forever','16a868','11111/10000/11111/00001/11111'),
 ('energy','b7d932','00110/01100/11111/00110/01100'),
 ('mystery','cc683c','01110/10001/00110/00000/00100'),
 ('summon','db3239','01110/10000/10111/10001/01110'),
 ('satchel','1a965b','11111/10000/11111/00001/11111'),
 ('discount','7741c3','11001/11010/00100/01011/10011'),
 ('parcel','4196c8','00100/01110/11111/01110/00100'),
 ('token','efb530','00100/01110/11011/01110/00100'),
 ('crown','edbd32','10101/11111/11111/01110/11111'),
 ('upgrade','437ab4','00100/01110/11111/00100/00100'),
 ('magnit','c62636','10001/11011/10101/10001/10001'),
 ('ginger','bb722f','10001/11011/10101/10001/10001')]
 def chunk(k,b):return struct.pack('>I',len(b))+k+b+struct.pack('>I',zlib.crc32(k+b))
 for name,col,glyph in shapes:
  cells={}
  def box(x,y,w,h,c):
   for j in range(y,y+h):
    for i in range(x,x+w):cells[i,j]=c
  if name in ('forever','discount','magnit','summon'):box(1,4,14,9,col);box(2,5,12,1,'441f41')
  elif name in ('token','ginger'):
   for y in range(16):
    for x in range(16):
     if (x-7.5)**2+(y-7.5)**2<43:cells[x,y]=col
  elif name=='energy':box(5,1,6,2,'bfb7b3');box(4,3,8,11,col);box(4,13,8,1,'c0c5d3')
  elif name=='crown':box(2,6,12,7,col);box(3,4,10,3,col);box(5,2,6,3,col)
  else:
   box(3,4,10,10,col);box(2,5,12,8,col);box(5,2,6,2,col);box(6,3,4,1,'331833')
  for j,row in enumerate(glyph.split('/')):
   for i,v in enumerate(row):
    if v=='1':cells[i+6,j+6]='fff8c3'
  for x,y in list(cells):
   if (x,y-1) not in cells:cells[x,y]='ffdfa4'
  def pix(x,y):
   if (x,y) in cells:return bytes.fromhex(cells[x,y]+'ff')
   if any((x+i,y+j) in cells for i,j in [(0,1),(0,-1),(1,0),(-1,0)]):return bytes.fromhex('2a1b29ff')
   return bytes(4)
  pixels=b''.join(bytes(1)+b''.join(pix(i//2,j//2) for i in range(32)) for j in range(32))
  yield name,b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',32,32,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(pixels))+chunk(b'IEND',b'')
