import { readFileSync,writeFileSync,copyFileSync,existsSync,readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename,extname } from 'node:path';

const json=path=>JSON.parse(readFileSync(path,'utf8'));
const hash=(path,algorithm='sha256')=>createHash(algorithm).update(readFileSync(path)).digest('hex');
const records=(text,label)=>[...text.matchAll(new RegExp(`\\[Bros Shield Input\\] ${label}: (\\{[^\\n]+\\})`,'g'))].map(match=>JSON.parse(match[1]));
const near=(a,b)=>Math.abs(a-b)<.004;
function retain(path) {
    const sha256=hash(path),storedPath=`.audit-cache/objects/${sha256}${extname(path)}`;
    if(!existsSync(storedPath))copyFileSync(path,storedPath);
    if(hash(storedPath)!==sha256)throw new Error('Changed retained Bros shield evidence');
    return {path,storedPath,sha256};
}
function retained(value) {
    if(!value||typeof value!=='object')return;
    if(value.storedPath&&hash(value.storedPath)!==value.sha256)throw new Error('Changed retained Bros shield evidence');
    for(const child of Object.values(value))retained(child);
}
const sources=['src/gameTest/java/com/cooptest/gametest/BrosShieldInputAudit.java','src/gameTest/java/com/cooptest/gametest/BrosInputAudit.java',
    ...['AuditBrosShieldMixin','AuditBrosStartMixin','AuditBrosReceiverMixin','AuditSpearDamageMixin','AuditDapInputMixin','AuditFireInputSendMixin']
        .map(name=>`src/gameTest/java/com/cooptest/gametest/mixin/${name}.java`),
    'src/gameTest/resources/coopmoves.tests.storage.mixins.json',
    ...['BrosHandler','BrosShield','BrosAbilities','BrosConfig','BrosFx','client/BrosClientHandler'].map(name=>`src/main/java/com/cooptest/bros/${name}.java`),
    ...['fabric12111','neoforge1211'].flatMap(variant=>['BrosShield','BrosHandler'].map(name=>`.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/bros/${name}.java`)),
    'src/main/java/com/cooptest/client/CoopAnimationHandler.java','scripts/verify-packaged.gradle','scripts/verify-fabric-packaged.gradle','scripts/collect-bros-shield-progress.mjs'];
function location(loader,target) {
    const nf=loader==='neoforge',build=nf?target==='26.2'?'build':`build/versions/${target}`:`build/fabric/${target}`;
    return {nf,build,base:`${build}/packaged-audit`,names:nf?['Bros-shieldHost','Bros-shieldGuest']:['Bros-shield-host','Bros-shield-guest']};
}
if(process.argv.includes('--negative')) {
    const label=process.argv[process.argv.indexOf('--negative')+1];
    if(!/^[a-z0-9-]{1,60}$/.test(label??''))throw new Error('Invalid Bros shield negative label');
    const key=process.argv.includes('--key')?process.argv[process.argv.indexOf('--key')+1]:'neoforge-26.2';
    const match=/^(neoforge|fabric)-(26\.1\.2|26\.2|26\.3)$/.exec(key??'');
    if(!match)throw new Error('Invalid Bros shield negative target');
    const [,loader,target]=match,{nf,base,names}=location(loader,target),logs=names.map(name=>`${base}/${name}.log`);
    const path=`dist/3.1.1-port.2/bros-shield-${label}-negative.json`;
    if(existsSync(path))throw new Error('Bros shield negative already retained');
    if(!logs.some(path=>readFileSync(path,'utf8').includes('AssertionError'))||logs.some(path=>readFileSync(path,'utf8').includes('[Bros Shield Input] PASS:')))
        throw new Error('Not a failing native Bros shield workflow');
    writeFileSync(path,JSON.stringify({checkedAt:new Date().toISOString(),key,
        artifact:retain(`${base}/${names[0]}/mods/coopmod${nf?'':'-fabric'}-3.1.1-port.2+mc${target}.jar`),logs:logs.map(retain),
        config:retain(`${base}/${names[0]}/config/coopmoves.json`),source:sources.map(retain),
        scope:'Retained failing normal Bros shield workflow; gameplay versus fixture attribution and later controls are recorded separately.'
    },null,2)+'\n');console.log('Retained native Bros shield failure');
}else{
    const parentPath='dist/3.1.1-port.2/todo-core-matrix.json',parent=json(parentPath);retained(parent);
    const classicBase='build/packaged-audit',classicResultPath=`${classicBase}/Bros-core-result.json`,classicResult=json(classicResultPath);
    const classicHostPath=`${classicBase}/Bros-coreHost.log`,classicHost=readFileSync(classicHostPath,'utf8');
    const classicPass=[...classicHost.matchAll(/\[Bros Input\] PASS: (\{[^\n]+\})/g)].map(match=>JSON.parse(match[1]));
    if(classicResult.minecraft!=='26.2'||classicResult.loader!=='neoforge'||classicResult.artifactSha512!==parent.matrix['neoforge-26.2'].sha512
        ||!classicResult.nativeMouseCallback||JSON.stringify(classicResult.phases)!=='[1,2,3,4,5,6,7,8,9,10,11]'
        ||classicPass.length!==1||classicPass[0].fillingTicks!==28||!near(classicPass[0].hostHealth,18.54)||!near(classicPass[0].guestHealth,18.54))
        throw new Error('Missing unchanged classic Bros fallback control');
    const classicInstalls=['Bros-coreHost','Bros-coreGuest'].map((name,index)=>{
        const path=`${classicBase}/${name}.log`,text=readFileSync(path,'utf8');
        const mod=`${classicBase}/${name}/mods/coopmod-3.1.1-port.2+mc26.2.jar`,pal=`${classicBase}/${name}/mods/${json('audit/pal-distributions.json').releases['26.2'].filename}`;
        if(hash(mod,'sha512')!==classicResult.artifactSha512||hash(pal,'sha512')!==classicResult.palSha512||!text.includes('[Packaged Audit] Origins verified')
            ||!text.includes(`[Bros Input] COMPLETE on ${index?'guest':'host'}`)||/AssertionError|#@!@# Game crashed!|\[Bros Shield Input\]/.test(text))
            throw new Error('Classic Bros fallback did not run independently of shield mode');
        return {log:retain(path),mod:retain(mod),pal:retain(pal),config:retain(`${classicBase}/${name}/config/coopmoves.json`)};
    });
    const controls=readdirSync('dist/3.1.1-port.2').filter(name=>/^bros-shield-.*-negative\.json$/.test(name)).map(name=>`dist/3.1.1-port.2/${name}`);
    for(const path of controls)retained(json(path));
    const matrix={};
    for(const target of process.argv.includes('--all')?['26.1.2','26.2','26.3']:['26.2'])for(const loader of process.argv.includes('--all')?['neoforge','fabric']:['neoforge']){
        const key=`${loader}-${target}`,previous=parent.matrix[key],{nf,build,base,names}=location(loader,target);
        const artifact=retain(`${build}/libs/coopmod${nf?'':'-fabric'}-3.1.1-port.2+mc${target}.jar`),sha512=hash(artifact.storedPath,'sha512');
        if(artifact.sha256!==previous.artifact.sha256)throw new Error(`Unexpected Bros shield production change: ${key}`);
        for(const path of controls){const value=json(path);if(value.key===key&&value.artifact.sha256!==artifact.sha256)throw new Error('Bros shield failure/control changed production');}
        const pal=json('audit/pal-distributions.json').releases[target],resultPath=`${base}/Bros-shield-result.json`,result=json(resultPath);
        if(result.minecraft!==target||result.loader!==loader||result.artifactSha512!==sha512||result.palSha512!==pal.sha512||result.clients!==2
            ||!result.survival||!result.nativeKeys||!result.nativeCombat||!result.nativeProjectiles||!result.realApartWait||!result.noGriefMode
            ||result.clocksSeeded!==false||result.shieldSeeded!==false||result.memorySeeded!==false||result.healthSeededAfterSetup!==false
            ||result.abilityStateSeeded!==false||result.nativeMouseCallback!==false
            ||JSON.stringify(result.phases)!=='[1,2,3,4,5,6,7,8,9]')throw new Error('Wrong Bros shield producer');
        const host=readFileSync(`${base}/${names[0]}.log`,'utf8'),one=label=>{const rows=records(host,label);if(rows.length!==1)throw new Error(`Wrong Bros shield record: ${label}`);return rows[0];};
        const pass=one('PASS'),volley=one('Volley'),before=one('Shatter before'),after=one('Shatter after'),recovered=one('Shatter recovered');
        const approach=one('Approach'),partial=one('Partial'),apartStart=one('Apart start'),apartComplete=one('Apart complete'),rush=one('Resumed Rush');
        if(pass.starts!==3||pass.shatters!==1||pass.memories!==6||pass.lookups!==6||pass.arrows!==20||pass.apartMs<45050||pass.rushTravel<4.5
            ||pass.hostHealth<2||pass.guestHealth<2||volley.count!==20||volley.shield!==40||new Set(volley.ids).size!==20
            ||!before.penalty||before.shield!==0||!before.ended||before.aHealth!==20||before.bHealth!==20||!after.penalty||after.aHealth!==2||after.bHealth!==2
            ||recovered.hostHealth!==2||recovered.guestHealth!==2||recovered.removed!==20||approach.after>=2.5||approach.after>=approach.before-.2
            ||partial.shield<=0||partial.shield>=20||apartStart.durationMs!==45050||apartComplete.elapsed<45050||!near(rush.shield,34)||rush.travel<4.5)
            throw new Error(`Missing native Bros shield shatter/memory/reformation: ${key}`);
        const starts=records(host,'Start'),remember=records(host,'Remember'),remembered=records(host,'Remembered');
        if(starts.length!==3||!near(starts[0].shield,40)||starts[1].shield<=0||starts[1].shield>=20||!near(starts[2].shield,40)
            ||starts.some(row=>!near(row.shield,row.expected))||remember.length!==6||remember.slice(0,2).some(row=>row.fraction!==0)
            ||remember.slice(2,4).some(row=>!near(row.fraction,starts[1].shield/40))||remember.slice(4).some(row=>!near(row.fraction,.85))
            ||remembered.length!==6||remembered.some(row=>Math.abs(row.actual-row.expected)>.002)
            ||remembered.slice(2,4).some(row=>row.actual<=0||row.actual>=.5||!row.memoryPresent)
            ||remembered.slice(4).some(row=>row.actual!==1||row.memoryPresent||row.elapsed<45050))throw new Error('Bros shield did not follow real remembered fractions');
        const damagesBefore=records(host,'Damage before'),damagesAfter=records(host,'Damage after');
        if(damagesBefore.length!==2||damagesAfter.length!==2||damagesBefore.some(row=>row.source!=='magic'||row.amount!==18||row.health!==20)
            ||damagesAfter.some(row=>row.source!=='magic'||row.amount!==18||row.health!==2||row.accepted!=='true'))throw new Error('Bros shield penalty is not native18-point magic damage');
        const installs=names.map((name,index)=>{
            const role=index?'AuditGuest':'AuditHost',path=`${base}/${name}.log`,text=readFileSync(path,'utf8'),configPath=`${base}/${name}/config/coopmoves.json`,cfg=json(configPath);
            if(!cfg.noGriefMode||cfg.brosShieldHp!==40||cfg.brosShatterDamage!==18||cfg.brosShieldRegenSeconds!==45||cfg.brosRushShieldCost!==6)throw new Error('Bros shield original defaults changed');
            const observed=[...host.matchAll(new RegExp(`\\[Bros Shield Input\\] Verified phase (-?\\d+) on ${role}:`,'g'))].map(match=>Number(match[1]));
            const line=phase=>host.split('\n').find(value=>value.includes(`[Bros Shield Input] Verified phase ${phase} on ${role}:`));
            if(JSON.stringify(observed)!=='[-2,-1,1,2,3,4,5,6,7,8,9]'||observed.some(phase=>Number(line(phase).match(/observedTicks=(\d+)/)?.[1]??0)<4)
                ||[2,5,9].some(phase=>!line(phase).includes('engaged=false, pal=[, ], firstPerson=false')||!line(phase).includes('inputChecked=true'))
                ||!line(2).includes('health=2.0'))throw new Error('Missing paired Bros shield health/recovery observations');
            const arms=records(text,'Arm'),ends=records(text,'End'),abilities=records(text,'Ability'),clocks=records(text,'End clock'),retired=records(text,'End retired');
            if(arms.length!==3||arms.some(row=>!row.armed)||ends.length!==(index?0:2)||JSON.stringify(abilities.map(row=>`${row.kind}:${row.down}`))!=='["0:true"]'
                ||clocks.length!==3||clocks.some(row=>row.clock<0)||retired.length!==3||retired.some(row=>row.ticks<10||row.ticks>14)||records(text,'Approach input').length!==1)
                throw new Error('Missing native Bros shield controls/end clocks');
            const mod=`${base}/${name}/mods/${basename(artifact.path)}`,library=`${base}/${name}/mods/${pal.filename}`;
            if(hash(mod,'sha512')!==sha512||hash(library,'sha512')!==pal.sha512||!text.includes('[Packaged Audit] Origins verified')
                ||!text.includes(`[Bros Shield Input] COMPLETE on ${index?'guest':'host'}`)||/AssertionError|#@!@# Game crashed!|\[Bros\].*(?:threw|failed)/.test(text))throw new Error('Wrong Bros shield install/runtime');
            return {mod:retain(mod),pal:retain(library),config:retain(configPath),log:retain(path),arms,ends,abilities,clocks,retired};
        });
        matrix[key]={artifact,sha512,result:retain(resultPath),pass,volley,before,after,recovered,approach,partial,apartStart,apartComplete,rush,starts,remember,remembered,damagesBefore,damagesAfter,installs,serverEvidence:previous.serverEvidence};
    }
    writeFileSync('dist/3.1.1-port.2/bros-shield-core-matrix.json',JSON.stringify({checkedAt:new Date().toISOString(),matrix,
        precedingCheckpoint:retain(parentPath),controls:controls.map(retain),source:sources.map(retain),
        classicFallback:{result:retain(classicResultPath),pass:classicPass[0],installs:classicInstalls},
        scope:'Prepared unarmored Survival actors, food/flat terrain/no-grief and twenty ownerless world-managed moving arrows are fixtures. No player position, motion, health, shield, session, memory or clock is seeded after setup. Actual G/H entry; real projectile exhaustion and18-point magic shatter penalty; both clients recover naturally, walk back via W/mouse aim and rearm with the actual partial remembered fraction; native Shift exit, original45-second real apart regeneration, full-strength rejoin, resumed native Rush/movement/cost and final paired end/input recovery. Real passive healing is preserved. Programmatic bound controls are not physical OS dispatch. Byte-identical production JARs inherit preceding425-case/178-codec/disabled/eight-QTE headless evidence, not fresh complete server-suite runs. Bro-on-bro shatter, other damage/loadouts/terrain, acoustic/pixel and broader lifecycle/observer/overlap checks remain separate; the whole-mod goal remains open.'
    },null,2)+'\n');console.log(`Collected ${Object.keys(matrix).length} Bros shield targets`);
}
