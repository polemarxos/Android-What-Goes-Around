"""Makes one single HTML page out of web/ (pictures inside, three.js and fonts from the web): python3 tools/page.py out.html"""
import base64,re,sys
h=open('web/index.html').read()
h=re.sub(r'img/(\w+)\.webp',lambda m:'data:image/webp;base64,'+base64.b64encode(open('web/'+m.group(0),'rb').read()).decode(),h)
h=h.replace('src="three.min.js"','src="https://cdnjs.cloudflare.com/ajax/libs/three.js/r128/three.min.js"').replace('href="fonts.css"','href="https://fonts.googleapis.com/css2?family=Sofia+Sans+Extra+Condensed:wght@700;900&family=Sofia+Sans:wght@500;700&display=swap"')
open(sys.argv[1],'w').write(h)
