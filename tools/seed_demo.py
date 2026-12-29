"""给模拟器里的调试版造一份测试数据（纯虚构）。用法: py seed.py 数据库文件"""
import sqlite3, sys, time, random, datetime as d
db=sqlite3.connect(sys.argv[1]); c=db.cursor(); random.seed(8)
MAC='00:11:22:33:44:55'
def cols(t): return [r[1] for r in c.execute(f'pragma table_info({t})')]
def ins(t,**k):
    cs=cols(t); bad=set(k)-set(cs); assert not bad,(t,bad,cs)
    full={r[1]:k.get(r[1], (0 if r[3] and r[5]==0 else None)) for r in c.execute(f'pragma table_info({t})').fetchall()}
    c.execute(f'insert or replace into {t} ({",".join(full)}) values ({",".join("?"*len(full))})',list(full.values()))
for t in ('DEVICE','USER','HUAWEI_ACTIVITY_SAMPLE','HUAWEI_SLEEP_STATS_SAMPLE','HUAWEI_SLEEP_STAGE_SAMPLE'): print(t,cols(t))
ins('USER',_id=1,NAME='test',BIRTHDAY=0,GENDER=2)
ins('DEVICE',_id=1,NAME='HUAWEI Band 8-000',MANUFACTURER='Huawei',IDENTIFIER=MAC,TYPE=0,TYPE_NAME='HUAWEIBAND8')
today=d.date.today(); now=int(time.time())
for back in range(40):
    if back in (3,4,17): continue           # 没戴的日子
    day=today-d.timedelta(back); s=int(time.mktime(day.timetuple()))
    for m in range(0,1440,5):
        ts=s+m*60
        if ts>now: break
        h=m/60; hr=int((55 if h<7 else 78)+random.gauss(0,6)+(35 if 18<=h<19 else 0)); st=0 if h<7.5 or h>22 else max(0,int(random.gauss(40,60)))
        for a,b,x,y,z in ((ts,ts+60,st,int(st*.7),hr),(ts+60,ts,-1,-1,-1)):
            ins('HUAWEI_ACTIVITY_SAMPLE',TIMESTAMP=a,DEVICE_ID=1,USER_ID=1,OTHER_TIMESTAMP=b,SOURCE=11,RAW_KIND=1,RAW_INTENSITY=0,STEPS=x,CALORIES=-1,DISTANCE=y,SPO=-1,HEART_RATE=z,RESTING_HEART_RATE=-1)
    bed=s+random.randint(-60,70)*60; wake=s+random.randint(400,500)*60
    if wake<now:
        ins('HUAWEI_SLEEP_STATS_SAMPLE',TIMESTAMP=bed*1000,DEVICE_ID=1,USER_ID=1,WAKEUP_TIME=wake*1000)
        t=bed
        while t<wake:
            ins('HUAWEI_SLEEP_STAGE_SAMPLE',TIMESTAMP=t*1000,DEVICE_ID=1,USER_ID=1,STAGE=random.choice([1,1,1,3,2,4 if random.random()<.3 else 1])); t+=random.randint(10,40)*60
db.commit(); print('ok')
