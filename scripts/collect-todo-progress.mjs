import { readFileSync,writeFileSync,copyFileSync,existsSync,readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename,extname } from 'node:path';
import { execFileSync,spawnSync } from 'node:child_process';

const json=path=>JSON.parse(readFileSync(path,'utf8'));
const hash=(path,algorithm='sha256')=>createHash(algorithm).update(readFileSync(path)).digest('hex');
const records=(text,label,prefix='Todo Input')=>[...text.matchAll(new RegExp(`\\[${prefix}\\] ${label}: (\\{[^\\n]+\\})`,'g'))].map(match=>JSON.parse(match[1]));
function retain(path) {
    const sha256=hash(path),storedPath=`.audit-cache/objects/${sha256}${extname(path)}`;
    if(!existsSync(storedPath)) copyFileSync(path,storedPath);
    if(hash(storedPath)!==sha256) throw new Error('Changed retained Todo evidence');
    return {path,storedPath,sha256};
}
function retained(value) {
    if(!value||typeof value!=='object') return;
    if(value.storedPath&&hash(value.storedPath)!==value.sha256) throw new Error('Changed retained Todo evidence');
    for(const child of Object.values(value)) retained(child);
}
const sources=['src/gameTest/java/com/cooptest/gametest/TodoInputAudit.java','src/gameTest/java/com/cooptest/gametest/BlackFlashInputAudit.java',
    ...['AuditTodoReceiverMixin','AuditTodoServerMixin','AuditDapInputMixin','AuditFireInputSendMixin','AuditClapServerMixin',
        'AuditBlackFlashRewardMixin','AuditSpearDamageMixin'].map(name=>`src/gameTest/java/com/cooptest/gametest/mixin/${name}.java`),
    'src/gameTest/resources/coopmoves.tests.storage.mixins.json','src/main/java/com/cooptest/blackflash/BlackFlashTodo.java',
    'src/main/java/com/cooptest/blackflash/BlackFlashSlideClient.java','src/main/java/com/cooptest/blackflash/BlackFlashConfig.java',
    'src/main/java/com/cooptest/blackflash/BlackFlashRewards.java','src/main/java/com/cooptest/ClapHandler.java',
    'src/main/java/com/cooptest/GrabInputHandler.java',
    ...['fabric12111','neoforge1211'].flatMap(variant=>['BlackFlashTodo','BlackFlashConfig'].map(name=>
        `.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/blackflash/${name}.java`)),
    'src/main/java/com/cooptest/client/CoopAnimationHandler.java','scripts/verify-packaged.gradle',
    'scripts/verify-fabric-packaged.gradle','scripts/collect-todo-progress.mjs'];
const location=(loader,target)=>{
    const nf=loader==='neoforge',base=`${nf?target==='26.2'?'build':`build/versions/${target}`:`build/fabric/${target}`}/packaged-audit`;
    const names=nf?['Todo-earnedHost','Todo-earnedGuest']:['Todo-earned-host','Todo-earned-guest'];
    return {nf,base,names};
};
function compareArchive(previous,current,key) {
    if(hash(previous)===hash(current)) return {identity:'byte-identical',changedEntries:[]};
    const java=name=>process.env.JAVA_HOME?`${process.env.JAVA_HOME}/bin/${name}`:name;
    const cp=json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
    const entries=path=>JSON.parse(execFileSync(java('java'),['--class-path',cp,'scripts/InspectAuditJar.java',path],{encoding:'utf8',maxBuffer:20*1024*1024}));
    const before=entries(previous),after=entries(current),orphan='com/cooptest/ChargedDapHandler$ScheduledPerfectDapEffect.class';
    const changed=[...new Set([...Object.keys(before),...Object.keys(after)])].filter(path=>before[path]!==after[path]);
    if(!['fabric-26.1.2','fabric-26.3'].includes(key)||JSON.stringify(changed)!==JSON.stringify([orphan])||!before[orphan]||after[orphan])
        throw new Error(`Unexpected Todo archive difference: ${key}: ${changed}`);
    const dependencies=execFileSync(java('jdeps'),['--ignore-missing-deps','-verbose:class','-filter:none',previous],{encoding:'utf8',maxBuffer:30*1024*1024});
    const incoming=dependencies.split('\n').filter(line=>/->\s+com\.cooptest\.ChargedDapHandler\$ScheduledPerfectDapEffect(?:\s|$)/.test(line));
    if(incoming.length) throw new Error('Removed Todo archive class still has incoming bytecode references');
    const source=spawnSync('git',['grep','-n','ScheduledPerfectDapEffect','HEAD','--','src','fabric/src'],{encoding:'utf8',maxBuffer:1024*1024});
    if(source.status!==1||source.stdout) throw new Error('Removed Todo archive class has a source reference, or source verification failed');
    const report=`dist/3.1.1-port.2/todo-${key}-orphan-dependencies.txt`;
    writeFileSync(report,dependencies);
    return {identity:'only-unreferenced-legacy-class-removed',changedEntries:changed,dependencies:retain(report)};
}
if(process.argv.includes('--negative')) {
    const label=process.argv[process.argv.indexOf('--negative')+1];
    if(!/^[a-z0-9-]{1,60}$/.test(label??'')) throw new Error('Invalid Todo negative label');
    const key=process.argv.includes('--key')?process.argv[process.argv.indexOf('--key')+1]:'neoforge-26.2';
    const match=/^(neoforge|fabric)-(26\.1\.2|26\.2|26\.3)$/.exec(key??'');
    if(!match) throw new Error('Invalid Todo negative target');
    const [,loader,target]=match,{nf,base,names}=location(loader,target);
    const logs=names.map(name=>`${base}/${name}.log`),path=`dist/3.1.1-port.2/todo-${label}-negative.json`;
    if(existsSync(path)) throw new Error('Todo negative already retained');
    if(!logs.some(path=>readFileSync(path,'utf8').includes('AssertionError'))||logs.some(path=>readFileSync(path,'utf8').includes('[Todo Input] PASS:')))
        throw new Error('Not a failing native Todo workflow');
    writeFileSync(path,JSON.stringify({checkedAt:new Date().toISOString(),key,
        artifact:retain(`${base}/${names[0]}/mods/coopmod${nf?'':'-fabric'}-3.1.1-port.2+mc${target}.jar`),logs:logs.map(retain),
        config:retain(`${base}/${names[0]}/config/coopmoves.json`),blackFlashConfig:retain(`${base}/${names[0]}/config/coopmoves_blackflash_config.json`),
        source:sources.map(retain),scope:'Retained failing native earned Todo workflow before the next change; gameplay versus fixture attribution is recorded separately.'
    },null,2)+'\n');
    console.log('Retained native Todo failure');
} else {
    const parentPath='dist/3.1.1-port.2/bros-core-matrix.json',parent=json(parentPath); retained(parent);
    const controls=readdirSync('dist/3.1.1-port.2').filter(name=>/^todo-.*-negative\.json$/.test(name)).map(name=>`dist/3.1.1-port.2/${name}`);
    for(const path of controls) {
        const value=json(path);retained(value);
        if(!parent.matrix[value.key]) throw new Error('Wrong Todo failure/control target');
        compareArchive(parent.matrix[value.key].artifact.storedPath,value.artifact.storedPath,value.key);
    }
    const matrix={};
    for(const target of process.argv.includes('--all')?['26.1.2','26.2','26.3']:['26.2']) for(const loader of process.argv.includes('--all')?['neoforge','fabric']:['neoforge']) {
        const key=`${loader}-${target}`,previous=parent.matrix[key],{nf,base,names}=location(loader,target);
        const artifactPath=`${base.replace(/\/packaged-audit$/,'')}/libs/coopmod${nf?'':'-fabric'}-3.1.1-port.2+mc${target}.jar`;
        const artifact=retain(artifactPath),sha512=hash(artifact.storedPath,'sha512'),pal=json('audit/pal-distributions.json').releases[target];
        const archiveComparison=compareArchive(previous.artifact.storedPath,artifact.storedPath,key);
        for(const path of controls) {
            const value=json(path);
            if(value.key===key&&value.artifact.sha256!==artifact.sha256) throw new Error('Todo retry changed the negative workflow production JAR');
        }
        const resultPath=`${base}/Todo-earned-result.json`,result=json(resultPath);
        if(result.minecraft!==target||result.loader!==loader||result.artifactSha512!==sha512||result.palSha512!==pal.sha512||result.clients!==2
            ||!result.survival||!result.earnedTodo||!result.nativeThrow||!result.nativeV||!result.nativePickedAttack
            ||result.clocksSeeded!==false||result.rewardEffectsSeeded!==false||result.slideStateSeeded!==false||JSON.stringify(result.phases)!=='[1,2,3,4,5,6]') throw new Error('Wrong Todo producer');
        const host=readFileSync(`${base}/${names[0]}.log`,'utf8');
        const one=(label,prefix)=>{const rows=records(host,label,prefix);if(rows.length!==1)throw new Error(`Wrong Todo record ${label}`);return rows[0];};
        const entry=one('Entry','Black Flash Input'),earned=one('PASS','Black Flash Input'),handoff=one('Earned handoff'),before=one('Swap before'),after=one('Swap after');
        const v=one('V send'),ray=one('Ray');
        const kick=one('Kick start'),damagesBefore=records(host,'Damage before'),damagesAfter=records(host,'Damage after'),pass=one('PASS');
        const nativeBefore=damagesBefore.filter(row=>row.source==='player'),nativeAfter=damagesAfter.filter(row=>row.source==='player');
        if(nativeBefore.length!==1||nativeAfter.length!==1) throw new Error('Expected exactly one native Todo kick damage request');
        const damageBefore=nativeBefore[0],damageAfter=nativeAfter[0];
        if(!entry.counted||entry.alwaysOn||entry.chance!==1||!earned.timeout||earned.entries!==1||earned.hostGrants!==1||earned.guestGrants!==1
            ||earned.hostStatsDelta!==1||earned.guestStatsDelta!==1||handoff.players!==2||before.target!=='AuditGuest'||!before.airborne||!before.thrown||!before.hasTodo
            ||!before.testPartnersEmpty||!after.accepted||v.phase!==4||v.count!==1||ray.target!=='AuditGuest'||ray.distance>50
            ||kick.partner==='none'||kick.distance>=3||damageBefore.amount!==30||damageBefore.elapsed<330
            ||damageBefore.health!==100||damageAfter.accepted!=='true'||damageAfter.health>=99||pass.swaps!==1||pass.kicks!==1||pass.damageRequests!==damagesBefore.length
            ||pass.hostGrants!==2||pass.guestGrants!==2||pass.hostHealth<=0||pass.guestHealth<=0) throw new Error(`Missing earned Todo native kick/reward flow: ${key}`);
        const rewards=records(host,'Reward');
        for(const role of ['AuditHost','AuditGuest']) {
            const rows=rewards.filter(row=>row.player===role);
            if(JSON.stringify(rows.map(row=>[row.count,row.active]))!=='[[1,false],[2,true]]'||rows[0].todo!==1200||rows[1].todo<=1200||rows[1].todo>2400
                ||rows.some(row=>row.health!==20||row.absorption!==8)) throw new Error('Todo rewards were not earned in order');
        }
        const statsPath=`${base}/${names[0]}/config/coopmoves_blackflash.json`,stats=json(statsPath);
        const ids=Object.keys(earned.stats);
        if(ids.length!==2||Object.keys(stats).length!==2||ids.some(id=>stats[id]?.name!==earned.stats[id].name||stats[id]?.daps!==earned.stats[id].daps||stats[id]?.kicks!==0))
            throw new Error('Todo native dap statistics changed unexpectedly');
        const installs=names.map((name,index)=>{
            const role=index?'AuditGuest':'AuditHost',path=`${base}/${name}.log`,text=readFileSync(path,'utf8');
            const mod=`${base}/${name}/mods/${basename(artifactPath)}`,library=`${base}/${name}/mods/${pal.filename}`;
            const configPath=`${base}/${name}/config/coopmoves.json`,blackPath=`${base}/${name}/config/coopmoves_blackflash_config.json`,cfg=json(blackPath);
            if(!json(configPath).noGriefMode||cfg.blackFlashChance!==1||!cfg.todoSlideEnabled||!cfg.slideRequiresYeetedPlayer||cfg.slideDurationMs!==6000
                ||cfg.slideStartSpeed!==.95||cfg.kickDamageMob!==30||cfg.slideStepBonus!==.5) throw new Error('Todo ability defaults changed');
            const observed=[...host.matchAll(new RegExp(`\\[Todo Input\\] Verified phase (\\d+) on ${role}:`,'g'))].map(match=>Number(match[1]));
            const line=phase=>host.split('\n').find(value=>value.includes(`[Todo Input] Verified phase ${phase} on ${role}:`));
            if(JSON.stringify(observed)!=='[1,2,3,4,5,6]'||observed.some(phase=>Number(line(phase).match(/observedTicks=(\d+)/)?.[1]??0)<4)
                ||!line(1).includes('grab_ready')||!line(1).includes(`firstPerson=${!index}`)||!line(2).includes('maps=true')||!line(3).includes('maps=true')
                ||!line(4).includes('todo_pose')||!line(4).includes(`slide=${!index}`)||!line(5).includes('drop_kick')||!line(6).includes('pal=[, ], firstPerson=false')
                ||!line(6).includes('maps=false, slide=false')||!line(6).includes('camera=FIRST_PERSON')||!line(6).includes('inputChecked=true')) throw new Error('Missing paired Todo observations/recovery');
            const slides=records(text,'Slide packet'),auras=records(text,'Aura packet'),cameras=records(text,'Camera packet'),attacks=records(text,'Native attack');
            if(auras.length!==2||!auras[0].active||auras[1].active||records(text,'Miss send').length
                ||(index?slides.length||cameras.length||attacks.length:slides.length!==2||!slides[0].active||slides[0].durationMs!==6000||slides[1].active
                    ||cameras.length!==1||cameras[0].durationMs!==1750||attacks.length!==1||!attacks[0].picked||!attacks[0].sliding)) throw new Error('Missing Todo native slide/attack/camera lifecycle');
            if(hash(mod,'sha512')!==sha512||hash(library,'sha512')!==pal.sha512||!text.includes('[Packaged Audit] Origins verified')
                ||!text.includes(`[Todo Input] COMPLETE on ${index?'guest':'host'}`)||/AssertionError|#@!@# Game crashed!/.test(text))throw new Error('Wrong Todo install/runtime');
            return {mod:retain(mod),pal:retain(library),config:retain(configPath),blackFlashConfig:retain(blackPath),log:retain(path),slides,auras,cameras,attacks};
        });
        matrix[key]={artifact,sha512,archiveComparison,result:retain(resultPath),entry,earned,handoff,v,ray,before,after,kick,damageBefore,damageAfter,damagesBefore,damagesAfter,rewards,stats:retain(statsPath),pass,installs,serverEvidence:previous.serverEvidence};
    }
    writeFileSync('dist/3.1.1-port.2/todo-core-matrix.json',JSON.stringify({checkedAt:new Date().toISOString(),matrix,
        precedingCheckpoint:retain(parentPath),controls:controls.map(retain),source:sources.map(retain),
        archiveBoundary:'Four production archives are byte-identical to the Bros checkpoint. Fabric26.1.2/26.3 remove only the stale ScheduledPerfectDapEffect class; every other entry matches, retained jdeps output has no incoming class dependency, and tracked production source contains no definition/reference. No active production logic changes. The pre-entry failure and its passing retry use the exact same production archive.',
        scope:'Prepared Survival/food/terrain and deterministic rare Black Flash roll are fixtures. Real G perfect dap earns Todo; no player position, velocity, health, rewards, stats, action clocks or slide ownership are seeded after earning. Native R pickup, held-mouse full-charge throw, airborne partner ray/V swap, slide movement/FOV/step/aura, actual picked-target gameMode attack, native delayed kick damage/rewards to both partners and paired PAL/first-person/camera/input recovery. World-managed helmeted100-health NPC has autonomous goals removed with native physics active. Its later vanilla landing damage is retained separately from the single30-point player kick. Programmatic bound inputs are not physical OS dispatch. Unchanged production JARs inherit the preceding425-case/178-codec/disabled/eight-QTE headless evidence; no fresh complete six-target server suite is claimed. The retained Fabric26.1.2 pre-Black-Flash entry timeout remains unattributed despite an unchanged passing retry; it is not silently treated as fixed. Fluid/step terrain traversals, fire immunity, missed/expired slide variants, destructive modes, acoustic/pixel and broader lifecycle/observer/overlap certification remain outside this normal earned-kick checkpoint.'
    },null,2)+'\n');
    console.log(`Collected ${Object.keys(matrix).length} Todo targets`);
}
