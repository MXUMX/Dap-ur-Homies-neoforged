import { readFileSync,writeFileSync,copyFileSync,existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename,extname } from 'node:path';
import { execFileSync } from 'node:child_process';

const json=path=>JSON.parse(readFileSync(path,'utf8'));
const hash=(path,algorithm='sha256')=>createHash(algorithm).update(readFileSync(path)).digest('hex');
const records=(text,label)=>[...text.matchAll(new RegExp(`\\[Bros Input\\] ${label}: (\\{[^\\n]+\\})`,'g'))].map(match=>JSON.parse(match[1]));
const near=(a,b,tolerance=.004)=>Math.abs(a-b)<tolerance;
function retain(path) {
    const sha256=hash(path),storedPath=`.audit-cache/objects/${sha256}${extname(path)}`;
    if(!existsSync(storedPath)) copyFileSync(path,storedPath);
    if(hash(storedPath)!==sha256) throw new Error('Changed retained Bros evidence');
    return {path,storedPath,sha256};
}
const sources=['src/gameTest/java/com/cooptest/gametest/BrosInputAudit.java',
    'src/gameTest/java/com/cooptest/gametest/mixin/AuditBrosMouseAccessor.java','src/gameTest/java/com/cooptest/gametest/mixin/AuditBrosReceiverMixin.java',
    'src/main/java/com/cooptest/bros/BrosHandler.java','src/main/java/com/cooptest/bros/BrosAbilities.java','src/main/java/com/cooptest/bros/BrosShield.java',
    'src/main/java/com/cooptest/bros/client/BrosClientHandler.java','src/main/java/com/cooptest/client/CoopAnimationHandler.java',
    ...['fabric12111','neoforge1211'].flatMap(variant=>['client/CoopAnimationHandler.java','bros/client/BrosClientHandler.java','bros/BrosPhysics.java']
        .map(path=>`.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/${path}`)),
    'scripts/verify-packaged.gradle','scripts/verify-fabric-packaged.gradle','scripts/collect-bros-progress.mjs'];
if(process.argv.includes('--negative')) {
    const label=process.argv[process.argv.indexOf('--negative')+1];
    if(!/^[a-z0-9-]{1,60}$/.test(label??'')) throw new Error('Invalid Bros negative label');
    const key=process.argv.includes('--key')?process.argv[process.argv.indexOf('--key')+1]:'neoforge-26.2';
    const match=/^(neoforge|fabric)-(26\.1\.2|26\.2|26\.3)$/.exec(key??'');
    if(!match) throw new Error('Invalid Bros negative target');
    const [,loader,target]=match,nf=loader==='neoforge',base=`${nf?target==='26.2'?'build':`build/versions/${target}`:`build/fabric/${target}`}/packaged-audit`;
    const names=nf?['Bros-coreHost','Bros-coreGuest']:['Bros-core-host','Bros-core-guest'];
    const logs=names.map(name=>`${base}/${name}.log`),path=`dist/3.1.1-port.2/bros-${label}-negative.json`;
    if(existsSync(path)) throw new Error('Bros negative already retained');
    if(!logs.some(path=>readFileSync(path,'utf8').includes('AssertionError'))||logs.some(path=>readFileSync(path,'utf8').includes('[Bros Input] PASS:')))
        throw new Error('Not a failing native Bros workflow');
    writeFileSync(path,JSON.stringify({checkedAt:new Date().toISOString(),key,
        artifact:retain(`${base}/${names[0]}/mods/coopmod${nf?'':'-fabric'}-3.1.1-port.2+mc${target}.jar`),logs:logs.map(retain),
        config:retain(`${base}/${names[0]}/config/coopmoves.json`),source:sources.map(retain),
        scope:'Retained failing native Bros workflow before the next change. Gameplay versus fixture attribution and subsequent controls are recorded separately.'
    },null,2)+'\n');
    console.log('Retained native Bros failure');
} else {
    function retained(value) {
        if(!value||typeof value!=='object') return;
        if(value.storedPath&&hash(value.storedPath)!==value.sha256) throw new Error('Changed retained Bros evidence');
        for(const child of Object.values(value)) retained(child);
    }
    const parentPath='dist/3.1.1-port.2/black-flash-core-matrix.json',parent=json(parentPath); retained(parent);
    const controls=['phase-gates-fixture','stationary-npc-fixture','first-person-exit'].map(label=>`dist/3.1.1-port.2/bros-${label}-negative.json`);
    for(const path of controls) {
        const value=json(path); retained(value);
        if(value.artifact.sha256!==parent.matrix['neoforge-26.2'].artifact.sha256) throw new Error('Wrong Bros failure/control lineage');
    }
    const negative=json(controls[2]);
    const clockControlPath='dist/3.1.1-port.2/bros-missing-end-clock-negative.json',clockControl=json(clockControlPath); retained(clockControl);
    for(const log of negative.logs) {
        const text=readFileSync(log.storedPath,'utf8');
        if(!text.includes('engaged=false, pal=[, ], firstPerson=true, health=18.54')||!text.includes('start=true, end=true')) throw new Error('Missing native Bros first-person exit failure');
    }
    const gateText=readFileSync(json(controls[0]).logs[0].storedPath,'utf8');
    if(!records(gateText,'Damage before').some(row=>row.phase===4&&row.entity==='Bros Pulse'&&row.amount===18)
        ||!gateText.includes('Bunker did not activate/drain')) throw new Error('Missing native phase-gate fixture failure');
    const java=name=>process.env.JAVA_HOME?`${process.env.JAVA_HOME}/bin/${name}`:name;
    const classpath=json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
    const entries=path=>JSON.parse(execFileSync(java('java'),['--class-path',classpath,'scripts/InspectAuditJar.java',path],{encoding:'utf8',maxBuffer:20*1024*1024}));
    const inspect=(path,name)=>execFileSync(java('javap'),['-p','-c','-s','-constants','-classpath',path,name],{encoding:'utf8',maxBuffer:5*1024*1024});
    const clockBefore=entries(negative.artifact.storedPath),clockAfter=entries(clockControl.artifact.storedPath);
    const clockChanged=[...new Set([...Object.keys(clockBefore),...Object.keys(clockAfter)])].filter(path=>clockBefore[path]!==clockAfter[path]);
    if(!clockChanged.includes('com/cooptest/client/CoopAnimationHandler.class')||clockChanged.some(path=>!/^com\/cooptest\/client\/CoopAnimationHandler(?:\$[^/]+)?\.class$/.test(path)))
        throw new Error('Bros cleanup-only intermediate changed unrelated entries');
    for(const log of clockControl.logs) if(!readFileSync(log.storedPath,'utf8').includes('engaged=false, pal=[, ], firstPerson=true, health=18.54'))
        throw new Error('Missing cleanup-only intermediate failure');
    const matrix={};
    for(const target of process.argv.includes('--all')?['26.1.2','26.2','26.3']:['26.2']) for(const loader of process.argv.includes('--all')?['neoforge','fabric']:['neoforge']) {
        const nf=loader==='neoforge',key=`${loader}-${target}`,previous=parent.matrix[key];
        const base=nf?target==='26.2'?'build':`build/versions/${target}`:`build/fabric/${target}`,network=`${base}/packaged-audit`;
        const pal=json('audit/pal-distributions.json').releases[target];
        const artifact=retain(`${base}/libs/coopmod${nf?'':'-fabric'}-3.1.1-port.2+mc${target}.jar`),sha512=hash(artifact.storedPath,'sha512');
        const before=entries(previous.artifact.storedPath),after=entries(artifact.storedPath);
        const changed=[...new Set([...Object.keys(before),...Object.keys(after)])].filter(path=>before[path]!==after[path]);
        if(!changed.includes('com/cooptest/client/CoopAnimationHandler.class')||changed.some(path=>!/^com\/cooptest\/client\/CoopAnimationHandler(?:\$[^/]+)?\.class$/.test(path))
            ||Object.keys(before).some(path=>!after[path])||Object.keys(after).some(path=>!before[path])) throw new Error(`Unexpected Bros production changes: ${key}: ${changed}`);
        for(const path of changed.filter(path=>path.includes('$'))) {
            const name=path.replaceAll('/','.').replace(/\.class$/,'');
            if(inspect(previous.artifact.storedPath,name)!==inspect(artifact.storedPath,name)) throw new Error('Bros nested semantics changed');
        }
        const resultPath=`${network}/Bros-core-result.json`,result=json(resultPath),phases=Array.from({length:11},(_,i)=>i+1);
        if(result.minecraft!==target||result.loader!==loader||result.artifactSha512!==sha512||result.palSha512!==pal.sha512||result.clients!==2
            ||!result.survival||!result.nativeKeys||!result.nativeMouseCallback||!result.nativeCombat||!result.noGriefMode
            ||result.clocksSeeded!==false||result.abilityStateSeeded!==false||result.shieldSeeded!==false||JSON.stringify(result.phases)!==JSON.stringify(phases)) throw new Error('Wrong Bros producer');
        const names=nf?['Bros-coreHost','Bros-coreGuest']:['Bros-core-host','Bros-core-guest'];
        const host=readFileSync(`${network}/${names[0]}.log`,'utf8'),pass=records(host,'PASS');
        const one=label=>{const rows=records(host,label);if(rows.length!==1) throw new Error(`Wrong Bros record ${label}`);return rows[0];};
        const movement=one('Movement'),rush=one('Rush'),pulse=one('Pulse'),bunker=one('Bunker hit'),normal=one('Normal hit'),projectile=one('Arrow intercepted');
        if(pass.length!==1||pass[0].fillingTicks!==28||pass[0].bunkerTicks<10||!near(pass[0].hostHealth,18.54)||!near(pass[0].guestHealth,18.54)
            ||movement.travel<5||movement.peakSpeed<.19||movement.peakSpeed>.24||Math.abs(movement.headingAfter-movement.headingBefore)<2
            ||!near(rush.shield,34)||rush.targetHealth>=99||rush.cooldown>112||!near(pulse.shield,26)||pulse.targetHealth>=99
            ||!near(bunker.shieldBefore-bunker.shieldAfter,3.68)||!near(bunker.hostHealth,19.84)||!near(bunker.guestHealth,19.84)
            ||!near(normal.shieldBefore-normal.shieldAfter,1.4)||!near(normal.hostHealth,18.54)||!near(normal.guestHealth,18.54)
            ||!near(40-normal.shieldBefore-3.68,pass[0].bunkerTicks*.06)||!near(normal.shieldAfter-projectile.shield,2)||projectile.reason!=='DISCARDED')
            throw new Error(`Missing native Bros movement/abilities/combat: ${key}`);
        const recharge=records(host,'Recharge tick');
        if(recharge.length!==28||recharge.some((row,index)=>row.index!==index+1||!near(row.shield,26+(index+1)*.5)
            ||!near(row.hostHealth,20-(index+1)*.05)||!near(row.guestHealth,20-(index+1)*.05))) throw new Error('Native recharge cost/gain differs');
        const damageBefore=records(host,'Damage before'),damageAfter=records(host,'Damage after');
        for(const [phase,label,amount] of [[3,'Bros Rush',18],[4,'Bros Pulse',10]]) {
            if(!damageBefore.some(row=>row.phase===phase&&row.entity===label&&row.amount===amount&&row.health===100)
                ||!damageAfter.some(row=>row.phase===phase&&row.entity===label&&row.amount===amount&&row.accepted==='true'&&row.health<99)) throw new Error('Missing native distinct ability damage');
        }
        if(damageBefore.some(row=>row.phase===4&&row.entity==='Bros Pulse'&&row.amount!==10)) throw new Error('Pulse target was contaminated by another attack');
        const actors=records(host,'Spawn');
        if(actors.length!==3||actors.some(row=>!row.goalsCleared||row.noAi)) throw new Error('Bros combat actors must keep native physics without autonomous goals');
        const installs=names.map((name,index)=>{
            const role=index?'AuditGuest':'AuditHost',path=`${network}/${name}.log`,text=readFileSync(path,'utf8');
            const mod=`${network}/${name}/mods/${basename(artifact.path)}`,library=`${network}/${name}/mods/${pal.filename}`;
            const configPath=`${network}/${name}/config/coopmoves.json`,config=json(configPath);
            const defaults={noGriefMode:true,brosWalkSpeed:.17,brosSprintMult:1.35,brosShieldHp:40,brosDomeRadius:2.2,brosMobDamageThrough:.65,
                brosPartnerShare:.5,brosRushDamage:18,brosRushTicks:8,brosRushCooldownTicks:120,brosRushShieldCost:6,brosPulseDamage:10,
                brosPulseCooldownTicks:160,brosPulseShieldCost:8,brosBunkerDrain:.06,brosBunkerDamageThrough:.08,brosRechargeFullTicks:80,brosRechargeHealthCost:.2};
            if(Object.entries(defaults).some(([name,value])=>config[name]!==value)) throw new Error('Bros native workflow changed ability defaults');
            const observed=[...host.matchAll(new RegExp(`\\[Bros Input\\] Verified phase (-?\\d+) on ${role}:`,'g'))].map(match=>Number(match[1]));
            const line=phase=>host.split('\n').find(value=>value.includes(`Verified phase ${phase} on ${role}:`));
            if(JSON.stringify(observed)!==JSON.stringify([-2,-1,...phases])||observed.some(phase=>Number(line(phase).match(/observedTicks=(\d+)/)?.[1]??0)<4)
                ||!line(1).includes('firstPerson=true')||!line(1).includes('inputChecked=true')||!line(1).includes('start=true')
                ||!line(11).includes('engaged=false, pal=[, ], firstPerson=false')||!line(11).includes('health=18.54')||!line(11).includes('end=true')
                ||!line(11).includes('ground=true')||!line(11).includes('inputChecked=true')) throw new Error('Missing paired Bros observations/recovery');
            const abilities=records(text,'Ability'),arms=records(text,'Arm'),ends=records(text,'End'),moves=records(text,'Move input'),mouse=records(text,'Mouse input');
            const endClock=records(text,'End clock'),endRetired=records(text,'End retired');
            if(JSON.stringify(abilities.map(row=>`${row.kind}:${row.down}`))!=='["0:true","1:true","2:true","2:false","3:true","3:false"]'
                ||arms.length!==1||!arms[0].armed||ends.length!==(index?0:1)||mouse.length!==10||mouse.some(row=>row.dx!==20)
                ||!moves.some(row=>row.forward>0)||!moves.some(row=>row.forward<0)||!moves.some(row=>row.right>0)||!moves.some(row=>row.right<0)
                ||!moves.some(row=>row.sprint)||!moves.some(row=>row.turn!==0)) throw new Error('Missing actual Bros input sequence');
            if(endClock.length!==1||![131,134].includes(endClock[0].ordinal)||endClock[0].clock<0||endRetired.length!==1
                ||endRetired[0].ticks<10||endRetired[0].ticks>14||endRetired[0].firstPerson) throw new Error('Bros expiry skipped the original end clock');
            if(hash(mod,'sha512')!==sha512||hash(library,'sha512')!==pal.sha512||!text.includes('[Packaged Audit] Origins verified')
                ||!text.includes(`[Bros Input] COMPLETE on ${index?'guest':'host'}`)||/AssertionError|#@!@# Game crashed!|\[Bros\].*(?:threw|failed)/.test(text)) throw new Error('Wrong Bros install/runtime');
            return {mod:retain(mod),pal:retain(library),config:retain(configPath),log:retain(path),abilities,arms,ends,moves,mouse,endClock,endRetired};
        });
        matrix[key]={artifact,sha512,changedProductionEntries:changed,result:retain(resultPath),pass:pass[0],movement,rush,pulse,bunker,normal,projectile,recharge,
            damageBefore,damageAfter,actors,installs,serverEvidence:previous.serverEvidence};
    }
    writeFileSync('dist/3.1.1-port.2/bros-core-matrix.json',JSON.stringify({checkedAt:new Date().toISOString(),matrix,
        precedingCheckpoint:retain(parentPath),controls:[...controls,clockControlPath].map(retain),source:sources.map(retain),
        endClockCorrection:'The first-person-stop-only intermediate still fails naturally: this NeoForge-derived port did not assign an animation clock to either Bros end state. Modern retained official Fabric already initializes both clocks while official NeoForge omits them. Both port states now enter the existing timed-state group, retaining the original10 ticks before local first-person/state cleanup. Native observers read the production clock and retirement duration without writing it.',
        scope:'Native paired G/H arming, base/mirrored entry/idle/end PAL, shared four-direction movement, sprint, native MouseHandler turn callback, real tap Rush/Pulse with separate world-managed targets, original costs/cooldowns, native shield recharge/health cost, held-H Bunker drain/shove and triggered native mob attack sharing, normal mob-hit control, world-ticked arrow interception and host Shift exit with paired health/first-person/input recovery. Only normal local Bros end-animation expiry adds first-person cleanup. Earlier phase-gate/Pulse-overlap and stationary NoAI actor requirements are retained as fixture negatives; corrected actors have autonomous goals removed but native physics active. Prepared Survival/loadout/food/terrain, no-grief and programmatic bound-key/mouse accumulator inputs are fixtures, not physical OS input, autonomous AI combat, acoustic/pixel certification, shield shatter/reformation, 45-second memory, all terrain/ledge/reentry/lifecycle/observer/overlap modes or the whole-mod goal. Inherited425-case/178-codec/disabled/eight-QTE headless evidence is not relabelled as fresh for the client-fix JARs.'
    },null,2)+'\n');
    console.log(`Collected ${Object.keys(matrix).length} Bros targets`);
}
