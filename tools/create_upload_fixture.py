"""Original 10 mm tile slice, deliberately inert for upload/import only."""
import io, struct, sys
from pathlib import Path
from PIL import Image, ImageDraw

out = Path(sys.argv[1] if len(sys.argv)>1 else ".")
out.mkdir(parents=True, exist_ok=True)
im=Image.new("RGB",(80,60),(25,33,45))
d=ImageDraw.Draw(im)
d.polygon([(12,30),(47,15),(68,28),(34,43)], fill=(99,204,195))
d.polygon([(12,30),(34,43),(34,47),(12,34)],fill=(50,113,120))
d.polygon([(34,43),(68,28),(68,32),(34,47)],fill=(62,150,151))
d.text((3,2),"UPLOAD ONLY",fill="white")
d.text((8,49),"10 mm TILE",fill="white")
buf=io.BytesIO(); im.save(buf,format="BMP"); bmp=buf.getvalue()
assert len(bmp)==14454 and bmp[:2]==b"BM"
header=b"xgcode 1.0\n\0"+struct.pack("<4I3I9H",0,58,14512,14512,0,0,0,11,200,0,2,0,0,0,0,0)
assert len(header)==58
rows=["; PRINTER_LAB_UPLOAD_ONLY_V1","; DO NOT PRINT. GEOMETRIC SLICE PREVIEW ONLY. NO ACTIVE COMMANDS.","; 10 x 10 x 1 mm tile; width 0.4 mm; layer 0.2 mm; model-local coordinates"]
for layer in range(1,6):
    rows.append(f"; LAYER {layer} Z={layer*.2:.2f}")
    for a in (.2,.6):
        rows.append(f"; PERIMETER ({a:.2f},{a:.2f}) -> ({10-a:.2f},{a:.2f}) -> ({10-a:.2f},{10-a:.2f}) -> ({a:.2f},{10-a:.2f}) -> ({a:.2f},{a:.2f})")
    for i in range(21):
        x=1+i*.4
        if layer%2: rows.append(f"; INFILL ({x:.2f},1.00) -> ({x:.2f},9.00)")
        else: rows.append(f"; INFILL (1.00,{x:.2f}) -> (9.00,{x:.2f})")
rows.append("; END UPLOAD ONLY")
payload=("\n".join(rows)+"\n").encode("ascii")
assert all(row.startswith(b";") for row in payload.splitlines())
(out/"Printer-Lab-10mm-upload-only.gx").write_bytes(header+bmp+payload)
# Standard ASCII STL, same original model, for later slicing in FlashPrint.
v=[(0,0,0),(10,0,0),(10,10,0),(0,10,0),(0,0,1),(10,0,1),(10,10,1),(0,10,1)]
faces=[((0,0,-1),(0,2,1)),((0,0,-1),(0,3,2)),((0,0,1),(4,5,6)),((0,0,1),(4,6,7)),((0,-1,0),(0,1,5)),((0,-1,0),(0,5,4)),((1,0,0),(1,2,6)),((1,0,0),(1,6,5)),((0,1,0),(2,3,7)),((0,1,0),(2,7,6)),((-1,0,0),(3,0,4)),((-1,0,0),(3,4,7))]
s=["solid original_tile"]
for n,f in faces:
    s.extend(["facet normal "+" ".join(map(str,n))," outer loop",*["  vertex "+" ".join(map(str,v[i])) for i in f]," endloop","endfacet"])
s.append("endsolid original_tile")
(out/"Printer-Lab-10mm-tile.stl").write_text("\n".join(s)+"\n")
print(f"GX {len(header+bmp+payload)} bytes, five geometric layers; no executable commands")
