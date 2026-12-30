import {readFileSync,writeFileSync,copyFileSync,existsSync,readdirSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {basename,extname} from 'node:path';
import {execFileSync} from 'node:child_process';
const json=p=>JSON.parse(readFileSync(p,'utf8'));
const hash=(p,a='sha256')=>createHash(a).update(readFileSync(p)).digest('hex');
function retain(path){const sha256=hash(path),storedPath=`.audit-cache/objects/${sha256}${extname(path)}`;if(!existsSync(storedPath))copyFileSync(path,storedPath);if(hash(storedPath)!==sha256)throw new Error('Changed retained pact evidence');return{path,storedPath,sha256};}
function retained(v){if(!v||typeof v!=='object')return;if(v.storedPath&&hash(v.storedPath)!==v.sha256)throw new Error('Changed retained pact evidence');for(const c of Object.values(v))retained(c);}
const sources=['src/gameTest/java/com/cooptest/gametest/PactInputAudit.java',...['AuditPactMixin','AuditPactChatMixin','AuditMahitoAudioMixin','AuditDapInputMixin','AuditFireInputSendMixin'].map(n=>`src/gameTest/java/com/cooptest/gametest/mixin/${n}.java`),
 'src/gameTest/java/com/cooptest/gametest/NeoForgeGameTestBootstrap.java','fabric/src/gametest/java/com/cooptest/fabric/test/FabricNetworkVerification.java','src/gameTest/resources/coopmoves.tests.storage.mixins.json',
 ...['fabric12111','neoforge1211'].flatMap(v=>['PactHandler','CoopMovesConfig'].map(n=>`.audit-cache/upstream/${v}-cfr-0.152/com/cooptest/${n}.java`)),
 'src/main/java/com/cooptest/PactHandler.java','src/main/java/com/cooptest/NormalFacingDapHandler.java','src/main/resources/assets/testcoop/sounds/true_friendship.ogg','scripts/verify-packaged.gradle','scripts/verify-fabric-packaged.gradle','scripts/collect-pact-progress.mjs'];
function location(loader,target){const nf=loader==='neoforge',build=nf?target==='26.2'?'build':`build/versions/${target}`:`build/fabric/${target}`;return{nf,build,base:`${build}/packaged-audit`,names:nf?['Pact-coreHost','Pact-coreGuest']:['Pact-core-host','Pact-core-guest']};}
const records=(t,l)=>[...t.matchAll(new RegExp(`\\[Pact Input\\] ${l}: (\\{[^\\n]+\\})`,'g'))].map(m=>JSON.parse(m[1]));
if(process.argv.includes('--negative')){
 const label=process.argv[process.argv.indexOf('--negative')+1],key=process.argv.includes('--key')?process.argv[process.argv.indexOf('--key')+1]:'neoforge-26.2';
 const m=/^(neoforge|fabric)-(26\.1\.2|26\.2|26\.3)$/.exec(key??'');if(!m||!/^[a-z0-9-]{1,60}$/.test(label??''))throw new Error('Invalid pact negative');
 const[,loader,target]=m,{nf,base,names}=location(loader,target),logs=names.map(n=>`${base}/${n}.log`),path=`dist/3.1.1-port.2/pact-${label}-negative.json`;
 if(existsSync(path)||!logs.some(p=>readFileSync(p,'utf8').includes('AssertionError'))||logs.some(p=>readFileSync(p,'utf8').includes('[Pact Input] PASS:')))throw new Error('Not a new failing pact workflow');
 writeFileSync(path,JSON.stringify({checkedAt:new Date().toISOString(),key,artifact:retain(`${base}/${names[0]}/mods/coopmod${nf?'':'-fabric'}-3.1.1-port.2+mc${target}.jar`),logs:logs.map(retain),config:retain(`${base}/${names[0]}/config/coopmoves.json`),source:sources.map(retain)},null,2)+'\n');console.log('Retained native pact failure');
}else{
 const parentPath='dist/3.1.1-port.2/bros-shield-core-matrix.json',parent=json(parentPath);retained(parent);
 const controls=readdirSync('dist/3.1.1-port.2').filter(n=>/^pact-.*-negative\.json$/.test(n)).map(n=>`dist/3.1.1-port.2/${n}`);for(const p of controls)retained(json(p));
 const conversionPath='dist/3.1.1-port.2/pact-audio-conversion.json',conversion=json(conversionPath);retained(conversion);
 if(hash('src/main/resources/assets/testcoop/sounds/true_friendship.ogg')!==conversion.converted.sha256||conversion.before.streams[0].codec_name!=='mp3'||conversion.after.streams[0].codec_name!=='vorbis')throw new Error('Wrong retained pact conversion');
 const java=process.env.JAVA_HOME?`${process.env.JAVA_HOME}/bin/java`:'java',cp=json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
 const entries=p=>JSON.parse(execFileSync(java,['--class-path',cp,'scripts/InspectAuditJar.java',p],{encoding:'utf8',maxBuffer:20*1024*1024}));
 const matrix={};
 for(const target of process.argv.includes('--all')?['26.1.2','26.2','26.3']:['26.2'])for(const loader of process.argv.includes('--all')?['neoforge','fabric']:['neoforge']){
  const key=`${loader}-${target}`,{nf,build,base,names}=location(loader,target),previous=parent.matrix[key],artifact=retain(`${build}/libs/coopmod${nf?'':'-fabric'}-3.1.1-port.2+mc${target}.jar`),sha512=hash(artifact.storedPath,'sha512');
  const before=entries(previous.artifact.storedPath),after=entries(artifact.storedPath),changed=[...new Set([...Object.keys(before),...Object.keys(after)])].filter(n=>before[n]!==after[n]);
  if(JSON.stringify(changed)!=='["assets/testcoop/sounds/true_friendship.ogg"]')throw new Error(`Unexpected pact production changes: ${key}: ${changed}`);
  if(after[changed[0]]!==conversion.converted.sha256||before[changed[0]]!==conversion.original.sha256)throw new Error('Pact archive does not contain the exact retained conversion');
  const pal=json('audit/pal-distributions.json').releases[target],rp=`${base}/Pact-core-result.json`,result=json(rp);
  if(result.minecraft!==target||result.loader!==loader||result.artifactSha512!==sha512||result.palSha512!==pal.sha512||result.clients!==2||!result.survival||!result.nativeG||!result.nativeInteractions||!result.nativeCommands||result.clocksSeeded!==false||result.countersSeeded!==false||result.pactStateSeeded!==false||JSON.stringify(result.phases)!==JSON.stringify(Array.from({length:14},(_,i)=>i+1)))throw new Error('Wrong pact producer');
  const host=readFileSync(`${base}/${names[0]}.log`,'utf8'),one=l=>{const a=records(host,l);if(a.length!==1)throw new Error(`Wrong pact record ${l}`);return a[0];},pass=one('PASS'),sealed=one('Sealed');
  if(pass.starts!==2||pass.seals!==1||pass.counts!==2||pass.declares!==2||pass.hostHealth!==20||pass.guestHealth!==20||sealed.elapsed<2000||sealed.confirmed)throw new Error('Native pact progression failed');
  for(const[name,delta]of Object.entries({daps:2,sealed:1,confirmed:1,broken:1,kept:0,dissolved:0}))if(pass.bond[name]!==pass.baseline[name]+delta)throw new Error('Pact counters differ');
  const savedPath=`${base}/${names[0]}/config/coopmoves_pacts.json`,saved=json(savedPath),bonds=Object.values(saved);
  if(bonds.length!==1||!bonds.some(b=>Object.entries(pass.bond).every(([k,v])=>b[k]===v)))throw new Error('Native pact counters were not saved');
  const installs=names.map((n,i)=>{
   const p=`${base}/${n}.log`,t=readFileSync(p,'utf8'),role=i?'AuditGuest':'AuditHost';
   const observed=[...host.matchAll(new RegExp(`\\[Pact Input\\] Verified phase (-?\\d+) on ${role}:`,'g'))].map(m=>Number(m[1]));
   if(JSON.stringify(observed)!==JSON.stringify([-2,-1,...Array.from({length:14},(_,i)=>i+1)]))throw new Error('Missing ordered paired pact observations');
   const line=phase=>host.split('\n').find(l=>l.includes(`[Pact Input] Verified phase ${phase} on ${role}:`));
   if(observed.some(p=>Number(line(p).match(/observedTicks=(\d+)/)?.[1]??0)<4)||[6,11,14].some(p=>!line(p).includes('pal=[, ], firstPerson=false, frozen=false, face=false, health=20.0')||!line(p).includes('inputChecked=true')))throw new Error('Missing paired pact animation/input recovery');
   const audio=records(t,'Audio'),charges=records(t,'Charge send'),interactions=records(t,'Native interact'),commands=records(t,'Command');
   if(!audio.length||audio.some(r=>!r.loaded)||charges.length!==2||interactions.length!==2||commands.length!==(i?4:5)||!t.includes('[Packaged Audit] Origins verified')||!t.includes(`[Pact Input] COMPLETE on ${i?'guest':'host'}`)||/AssertionError|#@!@# Game crashed!/.test(t))throw new Error('Missing native pact inputs/audio/recovery');
   const mod=`${base}/${n}/mods/${basename(artifact.path)}`,library=`${base}/${n}/mods/${pal.filename}`,configPath=`${base}/${n}/config/coopmoves.json`,cfg=json(configPath);
   if(hash(mod,'sha512')!==sha512||hash(library,'sha512')!==pal.sha512||cfg.pactSealHoldMs!==2000||cfg.pactHoldTimeoutMs!==400||cfg.pactDurationMs!==1800000)throw new Error('Wrong pact install/defaults');
   return{mod:retain(mod),pal:retain(library),config:retain(configPath),log:retain(p),audio,charges,interactions,commands};
  });
  matrix[key]={artifact,sha512,changed,result:retain(rp),pass,sealed,saved:retain(savedPath),installs,serverEvidence:previous.serverEvidence};
 }
 writeFileSync('dist/3.1.1-port.2/pact-core-matrix.json',JSON.stringify({checkedAt:new Date().toISOString(),matrix,precedingCheckpoint:retain(parentPath),controls:controls.map(retain),conversion:retain(conversionPath),source:sources.map(retain),scope:'Native G full charge, mutual gameMode interaction, original handshake/hold/seal and release clocks, seal/confirm/manual betrayal/repeated-declaration command control, exact native saved counter deltas, paired PAL/first-person/input recovery and native friendship sound decoding. Prepared Survival/food/terrain/no-grief and programmatic inputs are fixtures. Only the existing local friendship asset changes format; no active Java logic or pact timing changes. Prior server profiles are inherited, not fresh complete headless runs. Default30-minute kept outcome, automatic lethal betrayal, reload/reconnect, individual reputation attribution, physical/acoustic/pixel and broader lifecycle/overlap remain separate. The whole-mod goal remains open.'},null,2)+'\n');console.log(`Collected ${Object.keys(matrix).length} pact targets`);
}
