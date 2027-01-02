#!/bin/sh
# look.sh OUT.png name name ...   four pictures of build/bastion/show on one sheet
o=$1; shift
python3 - "$o" "$@" <<'P'
import sys
from PIL import Image
im=[Image.open('build/bastion/show/'+x+'.png') for x in sys.argv[2:]]; w,h=im[0].size; n=2 if len(im)>1 else 1
s=Image.new('RGB',(w*n,h*((len(im)+n-1)//n)))
for i,x in enumerate(im): s.paste(x,(i%n*w,i//n*h))
k=1920/s.size[0]; s.resize((1920,int(s.size[1]*k)),Image.LANCZOS).save(sys.argv[1])
P
