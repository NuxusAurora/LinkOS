"""Deterministic local renderer fixtures, never production/user documents.
Run using the bundled workspace Python, output is an explicit task directory.
"""
import argparse
from pathlib import Path
import subprocess
from docx import Document
from docx.shared import Inches, RGBColor
from openpyxl import Workbook
from openpyxl.styles import PatternFill, Font
from pptx import Presentation
from pptx.util import Inches as PInches
from pptx.dml.color import RGBColor as PColor
from reportlab.pdfgen import canvas

p=argparse.ArgumentParser()
p.add_argument('output',type=Path)
p.add_argument('--ffmpeg',required=True)
p.add_argument('--libreoffice',required=True)
a=p.parse_args();a.output.mkdir(parents=True,exist_ok=True)
d=Document();d.add_heading('A5 Word preview',0)
d.add_paragraph('Actual document content. First page thumbnail, not a file icon.')
t=d.add_table(rows=3,cols=2);t.cell(0,0).text='Item';t.cell(0,1).text='Result';t.cell(1,0).text='Preview';t.cell(1,1).text='Ready'
d.save(a.output/'word.sample.docx')
w=Workbook();s=w.active;s.title='First sheet'
for row in [('A5 Excel preview','Value'),('Images',12),('Documents',24),('Videos',36)]:s.append(row)
s.column_dimensions['A'].width=28;s.column_dimensions['B'].width=16
for cell in s[1]:cell.fill=PatternFill('solid',fgColor='2370A0');cell.font=Font(color='FFFFFF',bold=True)
s.print_options.horizontalCentered=True;w.save(a.output/'sheet.sample.xlsx')
r=Presentation();slide=r.slides.add_slide(r.slide_layouts[6]);shape=slide.shapes.add_shape(1,PInches(.5),PInches(.5),PInches(8),PInches(1.5));shape.fill.solid();shape.fill.fore_color.rgb=PColor(35,112,160)
shape.text='A5 PowerPoint preview';box=slide.shapes.add_textbox(PInches(1),PInches(3),PInches(7),PInches(2));box.text='First slide content\nDocuments and video thumbnails'
r.save(a.output/'slides.sample.pptx')
c=canvas.Canvas(str(a.output/'pages.sample.pdf'),pagesize=(400,560));c.setFillColorRGB(.8,.12,.12);c.rect(24,300,352,220,fill=1,stroke=0);c.setFillColorRGB(0,0,0);c.drawString(24,260,'A5 PDF first page');c.showPage();c.setFillColorRGB(.1,.2,.8);c.rect(0,0,400,560,fill=1);c.save()
profile=a.output/'fixture-lo-profile'
for src,ext in [('word.sample.docx','doc'),('sheet.sample.xlsx','xls'),('slides.sample.pptx','ppt')]:
    subprocess.run([str(Path(a.libreoffice).with_suffix('.com')),f'-env:UserInstallation={profile.resolve().as_uri()}','--invisible','--headless','--norestore','--convert-to',ext,'--outdir',str(a.output.resolve()),str((a.output/src).resolve())],check=True,timeout=120)
    assert (a.output/Path(src).with_suffix('.'+ext)).is_file()
subprocess.run([a.ffmpeg,'-hide_banner','-loglevel','error','-f','lavfi','-i','color=c=red:s=320x180:r=10:d=1','-c:v','libx264','-pix_fmt','yuv420p','-movflags','+faststart','-y',str(a.output/'clip.sample.mp4')],check=True,timeout=20)
for ext in ['pdf','docx','mp4']:(a.output/f'broken.{ext}').write_bytes(b'not a document or movie')
print('Fixtures: PDF, DOC/DOCX, XLS/XLSX, PPT/PPTX, H264 MP4 and broken files')
