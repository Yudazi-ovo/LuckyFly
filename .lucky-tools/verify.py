from pathlib import Path as P
import subprocess as sp,zipfile as z,json,os,tempfile
project=P(__file__).resolve().parent.parent
home=P.home()/'.gradle/caches'
m=home/'modules-2/files-2.1'
def lib(path): return next(p for p in m.glob(path+'/*/*.jar') if not p.stem.endswith(('sources','javadoc')))
tools=[lib(x) for x in ['net.fabricmc/tiny-remapper/0.11.1','net.fabricmc/mapping-io/0.7.1']]+[lib('org.ow2.asm/'+a+'/9.8') for a in ['asm','asm-tree','asm-commons','asm-analysis','asm-util']]
def run(cmd,*args):sp.run([P('C:/Program Files/Java/jdk-21/bin')/(cmd+'.exe'),*args],check=True)
def cp(files):return os.pathsep.join(map(str,files))
loom=home/'fabric-loom'
def mc(s):return next((loom/'minecraftMaven/net/minecraft'/('minecraft-merged'+s)).glob('*40359*/*.jar'))
def remap(a,b,f,t,game):run('java','-cp',cp(tools),'net.fabricmc.tinyremapper.Main',a,b,next(loom.glob('1.21.1/*40359*/mappings.tiny')),f,t,game)
w=project/'.lucky-tools/compile'
w.mkdir(exist_ok=True)
perms=lib('me.lucko/fabric-permissions-api/0.3.1')
api=z.ZipFile(w.parent/'LuckyFly-api.jar')
with z.ZipFile(w/'in.jar','w') as out:
 for jar in [perms]+[api.extract(n,w) for n in api.namelist() if n.endswith('.jar') and any('/'+s+'-' in n for s in ['fabric-api-base','fabric-command-api-v2','fabric-entity-events-v1','fabric-lifecycle-events-v1','fabric-networking-api-v1'])]:
  with z.ZipFile(jar) as source:
   for n in source.namelist():
    if n.endswith('.class'):out.writestr(n,source.read(n))
remap(w/'in.jar',w/'api.jar','intermediary','named',mc('-intermediary'))
libs=[lib(s) for s in ['net.fabricmc/fabric-loader/0.20.1','com.google.code.gson/gson/2.10.1','com.mojang/brigadier/*','com.mojang/authlib/*','com.mojang/datafixerupper/*','com.google.guava/guava/*','io.netty/netty-buffer/*','io.netty/netty-common/*']]
run('javac','--release','21','-proc:none','-encoding','UTF-8','-cp',cp([mc(''),w/'api.jar',*libs]),'-d',w/'out',*project.glob('src/main/java/**/*.java'))
run('jar','cf',w/'dev.jar','-C',w/'out','.')
dest=project/'build/libs/luckyfly-1.0.0.jar'
dest.parent.mkdir(exist_ok=True,parents=True)
remap(w/'dev.jar',w/'mod.jar','named','intermediary',mc(''))
meta=json.loads((project/'src/main/resources/fabric.mod.json').read_bytes())
meta['version']='1.0.0'
path='META-INF/jars/'+perms.name
meta['jars']=[{'file':path}]
with z.ZipFile(dest,'w',z.ZIP_DEFLATED) as out,z.ZipFile(w/'mod.jar') as mod:
 for n in mod.namelist():out.writestr(n,mod.read(n))
 out.write(perms,path)
 out.writestr('fabric.mod.json',json.dumps(meta))
with z.ZipFile(dest) as f:
 assert not f.testzip() and b'net/minecraft/class_3222' in f.read('dev/luckyfly/LuckyFly.class')
 print(f.namelist())
