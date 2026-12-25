import http from 'node:http'; import crypto from 'node:crypto'; import zlib from 'node:zlib';
const PORT=47810, now=()=>Date.now();
let seed=7; const R=()=>{seed=(seed*1103515245+12345)&0x7fffffff;return seed/0x7fffffff}; const pick=a=>a[Math.floor(R()*a.length)];
const A=['Phare','Valse','Minuit','Tournesol','Boulevard','Marée','Carrousel','Velours','Orage','Satellite','Citron','Tango','Mirage','Dimanche','Tempête','Lanterne'],B=['de minuit','des néons','en été','sur la jetée','à deux','du matin','sans fin','rouge','électrique','des ombres','au soleil',"d'avril"];
const ART=['Les Lampions','Clara Sauvage','Orchestre Pastis','Nina Volt','Les Cousins Germains','Radio Mimosa','Gaspard & Fils','Lou Tempête','Les Néons Doux','Marguerite Onze'];
const PAL=[['#E4572E','#F3A712','#A8C686'],['#29335C','#DB2B39','#F3A712'],['#5B8E7D','#F4E285','#BC4B51'],['#7B4B94','#D6F7A3','#F2C57C'],['#EF8354','#4F5D75','#BFC0C0'],['#2A9D8F','#E9C46A','#E76F51']];
const G=['Variété','Rock','Disco','Rap','Pop'];
const songs=Array.from({length:240},(_,i)=>({id:i+1,title:(i===0?'Le Phare de minuit':pick(A)+' '+pick(B)),artist:i===0?'Les Lampions':pick(ART),durationMs:150000+Math.floor(R()*120000),year:1965+Math.floor(R()*58),genre:pick(G),hasArtwork:i%11!==10,readiness:i%17===16?'processing':i%23===22?'new':'ready',lyricsKind:'word',isDuet:i%6===1,playCount:Math.floor(R()*30),palette:PAL[i%6]}));
const NAMES=[['Léa','🎤','#FF8A3D'],['Hugo','🎸','#7BE07B'],['Inès','🦊','#FFC145'],['Malik','🕺','#B28DFF'],['Zoé','🌈','#C6F06B'],['Papi Jean','👑','#5EC8C0'],['Camille','🐙','#E8D44D']];
const singers=NAMES.map(([name,emoji,colorHex],i)=>({id:i+1,name,emoji,colorHex,prefs:{hasPIN:i===5}}));
const entry=(i,ids,min)=>({id:'e'+i,song:songs[i],singers:ids.map(k=>singers[k-1]),addedBy:'pad1',addedAt:now(),estimatedStart:now()+min*60000});
const LINES=["Sur la jetée les lampes vacillent","Le vent du large a pris nos voix","On danse encore quand tout s'éteint","Et la marée revient vers toi","Garde la lumière du phare","Jusqu'au matin, jusqu'à demain","Les bateaux dorment sous la brume","Et moi je compte les étoiles qui tombent une à une","Oh minuit, minuit","Ne m'oublie pas"];
function lyr(){const lines=[];let t=3;for(let r=0;r<6;r++)LINES.forEach((x,i)=>{if(i===6)t+=7;const w=x.split(' ');const seg=w.map((q,k)=>({text:q,start:t+k*.42,end:t+k*.42+.4,endsWord:true}));lines.push({id:lines.length,start:t,end:t+w.length*.42,agent:i%4<2?'v1':'v2',segments:seg});t+=w.length*.42+.6});return lines}
const L=lyr();
let st={nowPlaying:{state:'idle'},queue:[],settings:{},singers,mic:{state:'running',deviceName:'Micro du Mac'},requests:[{id:'r1',track:{id:'c1',title:'Aérostat',artist:'Nina Volt',durationMs:200000},singers:[singers[1]],requestedAt:now(),votes:3}],mode:'karaoke',quizResumable:false,preparingByID:{'17':0.42},micSources:[{id:'input-0',name:'Micro 1',kind:'input',gain:1,muted:false,colorHex:'#FFB547'},{id:'phone-pad9',name:'Tablette salon',kind:'phone',padID:'pad9',gain:.8,muted:false,colorHex:'#7BE07B'}]};
let t0=now();
const P=(id,name,colorHex,sid,padID=null)=>({id,name,colorHex,singerIDs:[sid],padID,emoji:singers[sid-1].emoji});
const lea=(o)=>P('lea','Léa','#FF8A3D',1,o),hugo=o=>P('hugo','Hugo','#9BE564',2,o),ines=P('ines','Inès','#FFC145',3),malik=P('malik','Malik','#4FD08A',4);
const themes=[['t1','Années 80','calendar',40,10],['t2',"Chansons d'amour",'heart',30,20],['t3','Ça danse','dance',25,30],['t4','Duos mythiques','person.2',18,40],['t5','Génériques','sparkles',12,50]].map(([id,name,symbol,count,points])=>({id,name,kind:'k',symbol,count,points}));
const qs=i=>({id:songs[i].id,title:songs[i].title,artist:songs[i].artist,year:songs[i].year,hasArtwork:true,palette:songs[i].palette});
const W=['garde','la','lumière','du','phare'];
function quiz(phase,x={}){return{gameID:'g'+(x.gid||1),phase,phaseStartedAt:now(),format:'match',players:[hugo(),lea('pad1')],scores:{hugo:30,lea:50},currentPlayerIDs:['lea'],themes,song:qs(0),stage:'themes',holderID:'hugo',voiceVolume:.6,lines:L.slice(0,8),blank:{wordCount:5,letterCounts:[5,2,7,2,5],masks:[],hints:[]},clock:{positionMs:3000,at:now(),running:true},jokersLeft:{lea:{deuxMots:0,initiales:0,reecoute:1}},songChoices:[qs(0),qs(3)],recognition:{available:true},listening:{lea:true},chosenThemeID:['intro','board'].includes(phase)?null:'t3',...x}}
const cats=[['Pitch',88],['Rhythm',93],['Stability',81],['Energy',96]].map(([name,value])=>({name,value,note:name==='Pitch'?'Les aigus du refrain sont superbes':''}));
const scenes={
 idle(){st={...st,mode:'karaoke',quiz:null,result:null,nowPlaying:{state:'idle'},queue:[]}},
 wait(){scenes.play();st={...st,session:{id:1,startedAt:now(),playCount:3},nowPlaying:{state:'idle'},queue:st.queue}},
 play(){t0=now();st={...st,mode:'karaoke',quiz:null,result:null,nowPlaying:{entry:entry(0,[1],0),state:'playing',positionMs:0,positionAt:t0,guideVocal:.2,keyShift:0,tempo:1,lyricOffsetMs:0},queue:[entry(1,[2,3],4),entry(2,[4],8),entry(3,[5],12),entry(4,[1],16),entry(5,[6],20),entry(6,[7],24)]}},
 count(){scenes.play();st.nowPlaying.state='countdown'},
 result(){st={...st,mode:'karaoke',nowPlaying:{...st.nowPlaying,entry:entry(0,[1,2],0),state:'finished'},result:{entryID:'x'+now(),songTitle:songs[0].title,artist:songs[0].artist,singers:[singers[0],singers[1]],total:91,grade:'A',title:'Voix de velours',comment:'La salle en redemande.',categories:cats,badges:['Record de la soirée','Sans faute au refrain'],leaderboard:[],endedAt:now(),applause:87,details:[{id:'a',padID:'pad1',singerID:1,name:'Léa',colorHex:'#FF8A3D',total:96,grade:'S',title:'Légende du salon',comment:'Rien à redire, la salle est debout.',categories:cats},{id:'b',singerID:2,name:'Hugo',colorHex:'#7BE07B',total:84,grade:'B',title:'Solide',comment:'',categories:cats}]},leaderboard:[{name:'Léa',count:96,colorHex:'#FF8A3D'},{name:'Hugo',count:84,colorHex:'#7BE07B'},{name:'Inès',count:79,colorHex:'#FFC145'},{name:'Malik',count:71,colorHex:'#B28DFF'}]}},
 ask(){st={...st,mode:null,quiz:null}},
 quiz(){st={...st,mode:'quiz',quiz:null,quizResumable:true}},
 q(p,u){const x={};const g=u.get('g');if(g)x.gid=g;
  if(p==='reveal')Object.assign(x,{lines:L.slice(0,4),guesses:{lea:{words:['garde','la','lumiere','des','phares'],locked:true}},verdicts:{lea:[true,true,true,false,false]},expectedWords:W,revealedCount:5,roundPoints:{lea:30}});
  if(p==='outcome')Object.assign(x,{lines:L.slice(0,4),guesses:{lea:{words:W,locked:true}},verdicts:{lea:[1,1,1,1,1].map(()=>true)},expectedWords:W,revealedCount:5,roundPoints:{lea:30}});
  if(p==='answering')Object.assign(x,{lines:L.slice(0,4)}); if(p==='approach')x.clock={positionMs:12000,at:now(),running:true};
  if(p==='finaleOffer')Object.assign(x,{stage:'finale',finaleValues:[1000,2000,5000,10000,20000],finaleStep:2,finaleSecured:2000,jokersLeft:{lea:{deuxMots:0,initiales:1,reecoute:0}}});
  if(p==='gameOver')Object.assign(x,{gid:g||now(),winnerIDs:['lea'],scores:{hugo:30,lea:80},title:'Nouvelle tenante du titre',champion:{playerID:'lea',name:'Léa',streak:1,cagnotte:7000}});
  if(u.get('free'))Object.assign(x,{players:[hugo('pad1'),lea()]});
  if(u.get('booth'))Object.assign(x,{stage:'common',isolatedIDs:['hugo'],players:[hugo('pad1'),lea('other')]});
  if(u.get('ens'))Object.assign(x,{format:'ensemble',stage:null,holderID:null,players:[lea(),hugo(),ines,malik],scores:{lea:40,hugo:20,ines:60,malik:10},currentPlayerIDs:['lea','hugo','ines','malik'],guesses:{lea:{words:W,locked:true},hugo:{words:['garde','ta','lumière','','phare'],locked:true},ines:{words:W,locked:p!=='answering'},malik:{words:['prends','la'],locked:p!=='answering'}},...(p==='answering'?{}:{verdicts:{lea:W.map(()=>true),hugo:[true,false,true,false,true],ines:W.map(()=>true),malik:[false,true,false,false,false]},expectedWords:W,revealedCount:5,roundPoints:{lea:30,ines:30}})});
  if(u.get('parcours'))Object.assign(x,{format:'parcours',stage:null,holderID:null,players:[lea('pad1')],scores:{lea:30},levels:[10,20,30,40,50],levelIndex:2,themes:themes.slice(0,2).map(t=>({...t,points:null})),ladder:[{level:10,theme:'Années 80',right:true},{level:20,theme:'Ça danse',right:true},{level:30},{level:40},{level:50}]});
  st={...st,mode:'quiz',quiz:quiz(p,x)}},
};
const art={};
function png(id){if(art[id])return art[id];const N=300,s=songs[id-1]||songs[0],c=s.palette.map(h=>[1,3,5].map(k=>parseInt(h.slice(k,k+2),16)));const raw=Buffer.alloc(N*(N*3+1));const m=id%4;for(let y=0;y<N;y++)for(let x=0;x<N;x++){const dx=x-N*(.3+.1*(id%5)),dy=y-N*(.4+.1*(id%4)),r=Math.hypot(dx,dy);let k=m===0?Math.floor(r/38)%3:m===1?(x+y>N?1:0)+(r<70?1:0):m===2?Math.floor((Math.atan2(dy,dx)+4)*3)%3:Math.floor(x/50+y/90)%3;const q=c[Math.abs(k)%3],o=y*(N*3+1)+1+x*3;raw[o]=q[0];raw[o+1]=q[1];raw[o+2]=q[2]}
 const crcT=Array.from({length:256},(_,n)=>{let c=n;for(let k=0;k<8;k++)c=c&1?0xedb88320^(c>>>1):c>>>1;return c>>>0});const crc=b=>{let c=~0>>>0;for(const v of b)c=(crcT[(c^v)&255]^(c>>>8))>>>0;return(~c)>>>0};const ch=(t,d)=>{const l=Buffer.alloc(4);l.writeUInt32BE(d.length);const b=Buffer.concat([Buffer.from(t),d]),e=Buffer.alloc(4);e.writeUInt32BE(crc(b));return Buffer.concat([l,b,e])};const h=Buffer.alloc(13);h.writeUInt32BE(N,0);h.writeUInt32BE(N,4);h[8]=8;h[9]=2;
 return art[id]=Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),ch('IHDR',h),ch('IDAT',zlib.deflateSync(raw)),ch('IEND',Buffer.alloc(0))])}
const info=()=>({name:'Mac du salon',protocolVersion:1,minimumProtocolVersion:1,appVersion:'0.5.16',livePort:PORT+1,time:now()});
const ranked=n=>songs.slice(0,n).map((s,i)=>({song:s,count:20-i}));
const names=[['Léa',14,'#FF8A3D'],['Hugo',11,'#7BE07B'],['Inès',9,'#FFC145'],['Malik',6,'#B28DFF']].map(([name,count,colorHex])=>({name,count,colorHex}));
const nm=a=>a.map((n,i)=>({name:String(n),count:18-i*3}));
http.createServer((q,r)=>{const u=new URL(q.url,'http://x'),p=u.pathname,j=o=>{r.setHeader('content-type','application/json');r.end(JSON.stringify(o))};let m;
 if(p==='/mock'){const s=u.searchParams.get('s');(scenes[s]?scenes[s]():scenes.q(s,u.searchParams));cast('state',st);return j({ok:s})}
 if(p==='/v1/info')return j(info()); if(p==='/v1/pair')return j({token:'tok',padID:'pad1',role:'host',server:info()});
 if(m=p.match(/^\/v1\/songs\/(\d+)\/artwork/)){r.setHeader('content-type','image/png');return r.end(png(+m[1]))}
 if(p.match(/^\/v1\/songs\/\d+\/lyrics$/))return j({kind:'word',source:'mock',agents:u.searchParams.has('x')?[]:[{id:'v1',name:'Léa'},{id:'v2',name:'Hugo'}],lines:duet?L:L.map(l=>({...l,agent:'v1'}))});
 if(p.match(/smartkey/))return j({semitones:-2,reason:'Deux demi-tons plus bas pour ta voix'}); if(p.match(/\/songs\/\d+\/settings/))return j({});
 if(p==='/v1/songs'){const t=(u.searchParams.get('q')||'').toLowerCase();let l=songs.filter(s=>(s.title+' '+s.artist).toLowerCase().includes(t));if(u.searchParams.get('duet'))l=l.filter(s=>s.isDuet);if(u.searchParams.get('genre'))l=l.filter(s=>s.genre===u.searchParams.get('genre'));return j({songs:l.slice(0,60),total:l.length,catalog:t?[{id:'c1',title:'Aérostat',artist:'Nina Volt'}]:[]})}
 if(p==='/v1/browse'){const sh=(k,a,n=20)=>({kind:k,songs:songs.slice(a,a+n)});return j({shelves:[sh('tonight',5,8),sh('mostSung',20),sh('favorites',40,6),sh('duets',60),sh('recent',90),sh('ready',120),sh('neverSung',150)],genres:nm(G),decades:nm([1970,1980,1990,2000,2010])})}
 if(p.startsWith('/v1/suggestions'))return j(songs.slice(30,44).map(s=>({song:s,reason:pick(['Dans ta tessiture','Tu aimes Nina Volt','Parfait en duo'])})));
 if(p.endsWith('/wishes'))return j(+p.split('/')[3]<4?songs.slice(+p.split('/')[3]*9,+p.split('/')[3]*9+5):[]); if(p==='/v1/ratings')return j([{songID:21,singerID:1,favorite:true}]);
 if(p==='/v1/stats')return j({period:'tonight',totalPlays:23,totalMinutes:87,distinctSongs:21,topSongs:ranked(6),topArtists:nm(ART.slice(0,5)),topSingers:names,decades:nm([1970,1980,1990,2000,2010]),genres:nm(G),duetPairs:nm(['Léa & Hugo','Inès & Malik']),history:songs.slice(10,16).map((s,i)=>({song:s,singers:[singers[i%5]],startedAt:now()-i*300000,score:97-i*9,recordingID:i+1}))});
 if(p==='/v1/quiz/stats')return j({games:12,wordAccuracy:.74,roundAccuracy:.58,bestScore:120,longestStreak:6,holderName:'Hugo',holderWins:3,holderCagnotte:7000,holderSingerIDs:[2],averageSecondsToLock:4.2,jokersUsed:9});
 if(p==='/v1/recordings')return j(songs.slice(0,4).map((s,i)=>({id:i+1,songTitle:s.title,singers:[singers[i]],recordedAt:now(),score:80+i,shareToken:'t'}))); if(p==='/v1/translation/languages')return j([{code:'en',name:'Anglais'},{code:'es',name:'Espagnol'}]); if(p==='/v1/settings/profiles')return j([{name:'Soirée'},{name:'Calme'}]);
 if(p==='/v1/owner')return j({pinRequired:false,storage:{categories:[{id:'stems',name:'Pistes séparées',bytes:4.2e10|0?42000000000:0,items:200,clearable:true}],totalBytes:52000000000,diskFreeBytes:240000000000,diskTotalBytes:994000000000,biggestSongs:[]},pads:[{id:'pad1',name:'Tablette',role:'host',pairedAt:now(),connected:true}]});
 if(p==='/v1/owner/models'||p==='/v1/owner/audit')return j([]);
 if(p.startsWith('/v1/stats/singers'))return j({singer:singers[0],plays:3});
 if(p==='/v1/soundcheck')return j({outputName:'TV du salon',outputKind:'hdmi',musicVolume:.8,tvOn:false,mics:[{id:'input-0',name:'Micro du Mac',heard:true,level:.4},{id:'phone-pad9',name:'Tablette salon',heard:false,level:0,problem:'This mic is muted.'}]});
 if(p==='/v1/recap'){r.statusCode=404;return j({code:'x',message:'none'})}
 if(p==='/v1/mic/phone')return j({port:47999,key:Buffer.from('12345678').toString('base64'),sampleRate:24000});
 q.method==='GET'?(r.statusCode=404,j({code:'404',message:p})):j({});
}).listen(PORT);
let duet=!!process.env.DUET;
const socks=new Set();
function frame(s){const b=Buffer.from(s);let h;if(b.length<126)h=Buffer.from([129,b.length]);else if(b.length<65536){h=Buffer.alloc(4);h[0]=129;h[1]=126;h.writeUInt16BE(b.length,2)}else{h=Buffer.alloc(10);h[0]=129;h[1]=127;h.writeBigUInt64BE(BigInt(b.length),2)}return Buffer.concat([h,b])}
const cast=(type,data)=>{const f=frame(JSON.stringify({type,data}));for(const s of socks)s.write(f)};
const ws=http.createServer();ws.on('upgrade',(q,s)=>{s.write('HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: '+crypto.createHash('sha1').update(q.headers['sec-websocket-key']+'258EAFA5-E914-47DA-95CA-C5AB0DC85B11').digest('base64')+'\r\n\r\n');let buf=Buffer.alloc(0);
 s.on('data',d=>{buf=Buffer.concat([buf,d]);while(buf.length>=6){let n=buf[1]&127,o=2;if(n===126){n=buf.readUInt16BE(2);o=4}else if(n===127){n=Number(buf.readBigUInt64BE(2));o=10}if(buf.length<o+4+n)return;const k=buf.subarray(o,o+4),b=Buffer.from(buf.subarray(o+4,o+4+n).map((v,i)=>v^k[i%4])),op=buf[0]&15;buf=buf.subarray(o+4+n);if(op===8){s.end();return}if(op===9){s.write(Buffer.concat([Buffer.from([138,b.length]),b]));continue}if(op!==1)continue;const m=JSON.parse(b);on(m,s)}});s.on('close',()=>socks.delete(s));s.on('error',()=>socks.delete(s))});ws.listen(PORT+1);
function on(m,s){const D=m.data||{};if(m.type!=='auth')console.log(m.type,JSON.stringify(D).slice(0,120));
 if(m.type==='auth'){socks.add(s);s.write(frame(JSON.stringify({type:'hello',data:{server:info(),role:'host',padID:'pad1'}})));s.write(frame(JSON.stringify({type:'state',data:st})));return}
 if(m.type==='updateSettings')st={...st,settings:D};
 if(m.type==='enqueue')st={...st,queue:[...st.queue,{...entry(D.songID-1,D.singerIDs,30),id:'n'+now()}]};
 if(m.type==='remove')st={...st,queue:st.queue.filter(e=>e.id!==D.entryID)};
 if(m.type==='move'){const q=[...st.queue],i=q.findIndex(e=>e.id===D.entryID);const[e]=q.splice(i,1);q.splice(D.toIndex,0,e);st={...st,queue:q}}
 if(m.type==='transport'&&D.command==='pause'){const n=st.nowPlaying,pl=n.state==='playing';const pos=pl?n.positionMs+now()-n.positionAt:n.positionMs;st={...st,nowPlaying:{...n,state:pl?'paused':'playing',positionMs:Math.floor(pos),positionAt:now()}}}
 if(m.type==='setKey')st={...st,nowPlaying:{...st.nowPlaying,keyShift:D.semitones}}; if(m.type==='setTempo')st={...st,nowPlaying:{...st.nowPlaying,tempo:D.value}}; if(m.type==='setLyricOffset')st={...st,nowPlaying:{...st.nowPlaying,lyricOffsetMs:D.ms}}; if(m.type==='setGuideVocal')st={...st,nowPlaying:{...st.nowPlaying,guideVocal:D.value}};
 if(m.type==='setMode')st={...st,mode:D.mode,quiz:null}; if(m.type==='quizVoice'&&st.quiz)st={...st,quiz:{...st.quiz,voiceVolume:D.volume}};
 if(m.type==='quizStart')st={...st,quiz:quiz('intro',{format:D.format,players:D.players.map((p,i)=>({...p})),currentPlayerIDs:[D.players[0].id],scores:{},holderID:D.format==='match'?D.players[0].id:null})};
 if(['quizChooseTheme'].includes(m.type)&&st.quiz)st={...st,quiz:{...st.quiz,phase:'songReveal',phaseStartedAt:now(),chosenThemeID:D.themeID}};
 cast('state',st)}
setInterval(()=>{const n=st.nowPlaying;if(n.state==='playing'&&!st.quiz)cast('position',{positionMs:n.positionMs+now()-n.positionAt,at:now()})},1000);
setInterval(()=>{if(st.nowPlaying.state!=='playing')return;const l=()=>.3+.6*Math.random();cast('meter',{levels:[l()],sources:{'input-0':l(),'phone-pad9':l()}});cast('livePitch',{points:Array.from({length:8},(_,i)=>[i,60+Math.random(),1]),score:80,voices:[]});cast('progress',{songID:17,progress:Math.random(),readiness:'processing'})},125);
scenes.play();
