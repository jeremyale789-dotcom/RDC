import numpy as np, subprocess, os, sys, glob
from PIL import Image
from scipy import ndimage as ndi
S=256; COLS=16; N=216; ROWS=(N+COLS-1)//COLS
def key(img):
    a=np.asarray(img.convert('RGB')).astype(np.float32)
    mn=a.min(2); mx=a.max(2)
    cand=(mn>=165)&((mx-mn)<22)          # near-white / light-grey, unsaturated
    lab,n=ndi.label(cand)
    border=np.unique(np.concatenate([lab[0],lab[-1],lab[:,0],lab[:,-1]]));border=border[border>0]
    bg=np.isin(lab,border)
    bg=ndi.binary_dilation(bg,iterations=1)&(mn>=150)|bg
    alpha=np.ones(mn.shape,np.float32)
    v=a.mean(2)
    sh=np.clip((253-v)/253*1.15,0,1)     # drop shadow: black with alpha
    alpha[bg]=sh[bg]
    rgb=a.copy()
    rgb[bg]=0
    out=np.dstack([rgb,alpha*255]).astype(np.uint8)
    return Image.fromarray(out,'RGBA')
for i in range(1,7):
    f=glob.glob(f'/mnt/user-data/uploads/ruleta_{i}_*.webm')[0]
    d=f'fr{i}'; os.makedirs(d,exist_ok=True)
    subprocess.run(['ffmpeg','-v','error','-y','-i',f,'-vf','fps=24','-frames:v',str(N),f'{d}/%03d.png'],check=True)
    atlas=Image.new('RGBA',(S*COLS,S*ROWS),(0,0,0,0))
    fs=sorted(glob.glob(f'{d}/*.png'))
    for k,p in enumerate(fs[:N]):
        im=key(Image.open(p)).resize((S,S),Image.LANCZOS)
        atlas.paste(im,((k%COLS)*S,(k//COLS)*S))
    atlas.save(f'atlas{i}.png',optimize=True)
    print(i,len(fs),os.path.getsize(f'atlas{i}.png')//1024,'KB')
