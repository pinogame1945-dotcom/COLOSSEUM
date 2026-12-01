package com.colosseum.arena;

/** User-triggered, read-only developer diagnostics. Never reads form values,
 * cookies, storage, hidden raw HTML or network traffic. */
final class DomInspector {
 static String script(boolean includeText){return script(includeText,-1,-1);}
 static String tap(double x,double y){return script(false,x,y);}
 private static String script(boolean includeText,double x,double y){return "(()=>{const includeText="+includeText+";const tapX="+x+";const tapY="+y+";"+"""
 try{
   const lines=[];
   const clean=s=>String(s||'').replace(/\\s+/g,' ').trim();
   const safeToken=s=>/^[-A-Za-z0-9_:.@]{1,90}$/.test(s)&&!/[a-f0-9]{24,}/i.test(s)&&!/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}/i.test(s);
   const shown=e=>{if(!e||!e.isConnected||!e.getClientRects().length)return false;const s=getComputedStyle(e);return s.visibility!=='hidden'&&s.display!=='none';};
   const screen=e=>{const r=e.getBoundingClientRect();return r.bottom>0&&r.right>0&&r.top<innerHeight&&r.left<innerWidth;};
   const all=s=>Array.from(document.querySelectorAll(s));
   const query=s=>all(s).filter(shown);
   const states=['data-message-author-role','data-message-role','data-message-side','data-message-groupable','data-message-group-position','data-chat-bubble-surface-position','data-chat-bubble-surface-index','data-chat-bubble-surface-count','data-talvt-turn-state','data-hatch-markdown-streaming','data-state','data-slot','data-composer-input-variant','data-hatch-composer-variant','data-hatch-shell-hydration-state','aria-live','aria-busy','aria-disabled','aria-expanded','aria-pressed','role','type','contenteditable'];
   const stateValue=v=>/^(?:true|false|user|assistant|human|system|tool|developer|left|right|start|end|middle|first|last|single|only|complete|completed|done|idle|ready|pending|loading|streaming|generating|finished|running|error|stopped|success|open|closed|on|off|polite|assertive|none|log|article|textbox|button|status|presentation|main|feed|submit|text|search|default|stacked|single-line|multiline|[0-9]{1,3})$/i.test(v);
   const q=s=>String(s).replace(/&/g,'&amp;').replace(/"/g,'&quot;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
   function tag(e){
     let a=[];
     for(const k of ['id','class','data-testid']){
       if(!e.hasAttribute(k))continue;
       let v=e.getAttribute(k)||'';
       if(k==='class')v=v.split(/\\s+/).filter(safeToken).slice(0,5).join(' ');
       else if(!safeToken(v))v='[redacted]';
       if(v)a.push(k+'="'+q(v)+'"');
     }
     for(const k of states){
       if(!e.hasAttribute(k))continue;
       const v=e.getAttribute(k)||'';
       a.push(k+'="'+q(!v?'[present]':stateValue(v)?v:'[value omitted]')+'"');
     }
     const names=Array.from(e.attributes).map(a=>a.name).filter(n=>n.startsWith('data-')&&!states.includes(n)&&n!=='data-testid'&&safeToken(n)).slice(0,16);
     if(names.length)a.push('attrs="'+names.join(' ')+'"');
     return '<'+e.tagName.toLowerCase()+(a.length?' '+a.join(' '):'')+'>';
   }
   function path(e,depth=5){
     const p=[];for(let a=e;a&&p.length<depth;a=a.parentElement)p.unshift(tag(a));return p.join(' > ');
   }
   function label(e){
     const result=[];
     for(const k of ['aria-label','title']){
       const v=clean(e.getAttribute(k));
       if(!v)continue;
       if(/^(?:send(?: message| prompt)?|stop(?: generating| generation| response)?|copy(?: message| response)?|regenerate|retry|voice(?: mode)?|start voice|dictate|submit|cancel|attach(?: files)?|送信|メッセージを送信|回答を停止|生成を停止|停止|コピー|再生成|再試行|音声|音声モード|添付|キャンセル|new(?: chat| thread| conversation| side chat)|create(?: new)?(?: chat| thread| conversation| side chat)|add(?: chat| thread| side chat)|chat switcher|switch chat|open(?: chat)? menu|close(?: chat)? menu|menu|sidebar|main chat|side chats?|search|more|新規チャット|新しいチャット|チャットを作成|新規スレッド|新しいスレッド|サイドチャット(?:を作成|を追加)?|メインチャット|チャットを切り替え|メニュー|サイドバー|検索|その他|追加|新規作成|新規|[+＋])$/i.test(v))result.push(k+'='+v);
       else result.push(k+'=[present; value omitted]');
     }
     return result.join(' ');
   }
   // Read only bounded geometry of the observed primary composer action.
   const deepAction='[role="button"].ds-button--primary.ds-button--filled.ds-button--circle';
   function iconProbe(e){
     const classes=(e.getAttribute('class')||'').split(/\\s+/).filter(safeToken).slice(0,32).join(' ');
     const svgs=Array.from(e.querySelectorAll('svg'));
     const parts=[];let incomplete=svgs.length>2;
     for(const svg of svgs.slice(0,2)){
       const nodes=Array.from(svg.querySelectorAll('path,rect,circle,line,polyline,polygon,ellipse'));
       incomplete=incomplete||nodes.length>12||!!svg.querySelector('use,image,foreignObject');
       for(const n of nodes.slice(0,12)){
         const a=[];
         for(const k of ['d','points','x','y','x1','x2','y1','y2','width','height','rx','ry','cx','cy','r','transform']){
           const v=n.getAttribute(k);
           if(v===null)continue;
           const valid=k==='d'?/^[MmZzLlHhVvCcSsQqTtAaEe0-9.,+\\s-]+$/.test(v):k==='transform'?/^[A-Za-z0-9.,+()\\s-]+$/.test(v):/^[0-9.eE,+\\s-]+$/.test(v);
           if(!valid||v.length>1600){incomplete=true;continue;}
           a.push(k+'='+v.trim().replace(/\\s+/g,' '));
         }
         parts.push(n.localName+' '+a.join(' '));
       }
     }
     const material=parts.join('|');
     let hash=2166136261;for(let i=0;i<material.length;i++)hash=Math.imul(hash^material.charCodeAt(i),16777619);
     const sig=material&&!incomplete?(hash>>>0).toString(16).padStart(8,'0'):'unknown';
     const aria=e.getAttribute('aria-disabled');
     return {summary:'icon='+sig+' svg='+svgs.length+' shapes='+parts.length+' incomplete='+incomplete+' aria-disabled='+(aria===null?'absent':/^(true|false)$/.test(aria)?aria:'present')+' disabled='+Boolean(e.disabled)+' onScreen='+screen(e),classes,parts};
   }
   function emitIcon(e){
     const p=iconProbe(e);lines.push('action '+p.summary,'action classes='+p.classes);
     for(const s of p.parts)lines.push('geometry: '+s);
     return p.summary;
   }
   function section(title,s,limit,depth=4){
     const raw=all(s),visible=raw.filter(shown);
     lines.push('','['+title+'] total='+raw.length+' rendered='+visible.length+' onScreen='+visible.filter(screen).length);
     for(const e of visible.slice(-limit))lines.push(path(e,depth)+(e.matches('button,[role="button"]')?' / '+label(e)+' disabled='+Boolean(e.disabled||e.getAttribute('aria-disabled')==='true'):''));
     return visible;
   }

   // Report only fixed route words, identifier shape, and recognized query names.
   const routeShape=()=>{
     const known=/^(?:app|chat|chats|c|g|thread|threads|conversation|conversations|side-chat|side-chats|main|home|new|agent|agents|muse|hatch|history|grok|deepseek|s|session|sessions)$/i;
     const shape=s=>known.test(s)?s:/^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$/i.test(s)?':uuid':/^[0-9]+$/.test(s)?':numeric':/^[A-Za-z0-9_-]{16,128}$/.test(s)?':opaque-id':':segment';
     const p=location.pathname.split('/').filter(Boolean).map((s,i)=>location.hostname==='chat.deepseek.com'&&i===0&&s==='a'?'a':shape(s)).join('/');
     const allowed=/^(?:threadId|thread_id|conversationId|conversation_id|chatId|chat_id|thread|conversation|chat)$/i;
     const keys=Array.from(new URLSearchParams(location.search).keys()).filter(k=>allowed.test(k));
     return '/'+p+' / known query keys='+(keys.length?Array.from(new Set(keys)).join(','):'none')+' / fragment='+(location.hash?'present':'none');
   };
   const navSelector='button,[role="button"],[role="menuitem"],[role="tab"],a[href]';
   const navRoot='nav,aside,[role="navigation"],[role="menu"],[role="dialog"],[data-testid="hatch-chat-leading-controls"],[data-testid="hatch-chat-switcher-trigger"]';
   const excludedNav='[data-message-item],[data-response-body],[data-virtualized-turn],[data-hatch-composer-root],[data-thread-scroll-footer],[data-composer-input],[data-testid="hatch-thread-row"]';
   const controlText=e=>{
     const v=clean(e.innerText);
     return /^(?:[+＋]|サイドチャット|メインチャット|新規作成|新規チャット|新しいチャット|新規スレッド|チャットを作成|新しいスレッド|追加|検索|New chat|New thread|New conversation|Side chats?|Main chat|Create chat|Add chat)$/i.test(v)?v:v?'[text omitted]':'';
   };
   const details=e=>path(e,5)+' / '+label(e)+' text='+controlText(e)+' disabled='+Boolean(e.disabled||e.getAttribute('aria-disabled')==='true');
   function navSection(){
     const visible=query(navSelector).filter(e=>screen(e)&&!e.closest(excludedNav));
     const preferred=visible.filter(e=>e.closest(navRoot)||label(e)&&!label(e).includes('[present; value omitted]')||controlText(e)&&controlText(e)!=='[text omitted]');
     const ordered=Array.from(new Set([...preferred,...visible]));
     lines.push('','[navigation controls] onScreen='+visible.length+' priority='+preferred.length+' shown='+Math.min(24,ordered.length));
     for(const e of ordered.slice(0,24))lines.push(details(e));
   }
   lines.push('host='+location.hostname,'route shape='+routeShape(),'readyState='+document.readyState,'mode='+(includeText?'STRUCTURE + TEST TEXT':'STRUCTURE ONLY'),'viewport='+innerWidth+'x'+innerHeight);
   if(tapX>=0&&tapX<=1&&tapY>=0&&tapY<=1){
     const px=Math.max(0,Math.min(innerWidth-1,Math.floor(tapX*innerWidth)));
     const py=Math.max(0,Math.min(innerHeight-1,Math.floor(tapY*innerHeight)));
     const hit=document.elementFromPoint(px,py);
     lines.push('','[selected element — read only] point='+px+','+py);
     if(!hit)return JSON.stringify({status:'ok',report:lines.concat(['No element at point']).join('\\n'),summary:'tap:no_element'});
     lines.push('hit: '+path(hit,location.hostname==='chat.deepseek.com'?12:6));
     const control=hit.closest(navSelector);
     let tapExtra='';
     if(control){
       if(location.hostname==='chat.deepseek.com'&&control.matches(deepAction)&&control.closest('._020ab5b'))tapExtra=emitIcon(control);
       lines.push('nearest control: '+details(control));
       lines.push('control parent: '+(control.parentElement?path(control.parentElement,6):'none'));
       const adjacent=control.parentElement?Array.from(control.parentElement.children).filter(e=>e!==control&&shown(e)).slice(0,8):[];
       for(const e of adjacent)lines.push('sibling: '+path(e,3)+' / '+label(e)+' text='+controlText(e));
       const icons=Array.from(control.querySelectorAll('svg,[data-testid]')).slice(0,8);
       for(const e of icons)lines.push('child: '+path(e,3));
     }else lines.push('No button/link ancestor; inspect hit and parent structure.');
     lines.push('No click dispatched. No form values, cookies, storage, raw URL identifiers or network requests.');
     return JSON.stringify({status:'ok',report:lines.join('\\n').slice(0,18000),summary:'tap:'+(control?'control':'element')+(tapExtra?' | '+tapExtra:'')});
   }
   // Put new-provider evidence first, before the generic verbose navigation report.
   const deep=location.hostname==='chat.deepseek.com';
   const claude=location.hostname==='claude.ai';
   let deepSummary='';
   if(deep){
     const editors=query('textarea,[contenteditable="true"],[role="textbox"]');
     const controls='button,[role="button"],[type="submit"],[aria-label],[tabindex]';
     const actions=query(deepAction).filter(e=>e.closest('._020ab5b'));const actionSummaries=[];
     lines.push('','[DeepSeek action geometry] rendered='+actions.length);
     for(const e of actions.slice(0,3))actionSummaries.push(emitIcon(e));
     const semantic='[data-message-id],[data-message-role],[data-role],[data-testid*="message"],[data-testid*="response"],[role="article"],article,[role="log"],[class*="message"],[class*="markdown"],[class*="response"],[class*="thinking"],[class*="reasoning"]';
     const candidates=query(semantic);
     lines.push('','[DeepSeek probe: editors and nearby controls] renderedEditors='+editors.length+' onScreen='+editors.filter(screen).length);
     for(const e of editors.slice(0,2)){
       lines.push('editor: '+path(e,9));
       let a=e.parentElement;
       for(let depth=0;a&&depth<6;depth++,a=a.parentElement){
         const bs=Array.from(a.querySelectorAll(controls)).filter(x=>x!==e&&!x.contains(e)&&shown(x));
         lines.push('ancestor '+(depth+1)+': '+tag(a)+' controls='+bs.length);
         if(bs.length){for(const x of bs.slice(0,10)){lines.push(path(x,4)+' / '+label(x)+' disabled='+Boolean(x.disabled||x.getAttribute('aria-disabled')==='true'));const icon=x.querySelector('svg');if(icon)lines.push(' icon: '+tag(icon));}if(bs.length>=3)break;}
       }
     }
     lines.push('','[DeepSeek probe: conversation candidates] rendered='+candidates.length+' onScreen='+candidates.filter(screen).length);
     const rows=query('.ds-virtual-list-visible-items [data-virtual-list-item-key]');
     lines.push('','[DeepSeek row markers] rendered='+rows.length+' onScreen='+rows.filter(screen).length);
     const keys=rows.map(e=>e.getAttribute('data-virtual-list-item-key')||'');
     lines.push('nonemptyKeys='+keys.filter(Boolean).length+' uniqueNonemptyKeys='+new Set(keys.filter(Boolean)).size);
     for(const e of rows.slice(-6))lines.push('row '+tag(e)+' userParts='+e.querySelectorAll('.ds-message .ds-collapsible-text').length+' answerParts='+e.querySelectorAll('.ds-assistant-message-main-content').length+' controls='+e.querySelectorAll('[role="button"],button').length);
     const anchors=candidates.filter(e=>e.matches('[data-message-id],[data-message-role],[data-role],[role="article"],article,[role="log"],[class*="message"],[class*="markdown"]'));
     for(const e of Array.from(new Set([...anchors.slice(-8),...candidates.slice(-5)])))lines.push(path(e,8));
     const body=query('p,pre,blockquote,li').filter(screen);
     lines.push('','[DeepSeek probe: visible content structure] count='+body.length);
     for(const e of body.slice(-5))lines.push(path(e,9));
     const busy=query('[aria-busy],[role="status"],[role="alert"],[data-state],[class*="loading"],[class*="streaming"],[class*="generating"]');
     lines.push('','[DeepSeek probe: state candidates] rendered='+busy.length);
     for(const e of busy.slice(-8))lines.push(path(e,5));
     const visibleControls=query(controls).filter(e=>screen(e));
     const allowedLabels=visibleControls.map(label).filter(x=>x&&!x.includes('[present; value omitted]'));
     deepSummary='DeepSeek actions='+actionSummaries.join('; ')+' | rows='+rows.length+' | DeepSeek editors='+editors.length+' | candidates='+candidates.length+' | stateCandidates='+busy.length+' | labels='+allowedLabels.slice(-10).join('; ');
     lines.push('','[DeepSeek quick summary]',deepSummary,'Candidates are unverified. No message text or form values read in structure mode.');
   }
   let claudeSummary='';
   if(claude){
     const editors=query('textarea,[contenteditable="true"],[role="textbox"]');
     const selector='button,[role="button"],[type="submit"]';
     lines.push('','[Claude probe: editors / composer controls] renderedEditors='+editors.length+' onScreen='+editors.filter(screen).length);
     for(const e of editors.slice(-3)){
       lines.push('editor: '+path(e,10));
       let a=e.parentElement;
       for(let depth=0;a&&depth<7;depth++,a=a.parentElement){
         const bs=Array.from(a.querySelectorAll(selector)).filter(x=>shown(x)&&screen(x)&&!x.contains(e));
         lines.push('ancestor '+(depth+1)+': '+tag(a)+' controls='+bs.length);
         if(bs.length){for(const x of bs.slice(-12)){lines.push(path(x,5)+' / '+label(x)+' disabled='+Boolean(x.disabled||x.getAttribute('aria-disabled')==='true'));const icon=x.querySelector('svg');if(icon)lines.push('icon: '+tag(icon));}if(bs.length>=3)break;}
       }
     }
     const candidates=query('[data-message-id],[data-message-role],[data-message-author-role],[data-turn-id],[data-testid*="message"],[data-testid*="response"],[data-testid*="turn"],[data-is-streaming],[class*="message"],[class*="markdown"],[class*="streaming"],article,[role="log"]');
     lines.push('','[Claude probe: conversation candidates] rendered='+candidates.length+' onScreen='+candidates.filter(screen).length);
     for(const e of candidates.slice(-20))lines.push(path(e,8));
     const markerSelectors=['[data-message-id]','[data-testid="user-message"]','[data-testid="assistant-message"]','[data-is-streaming]','.font-claude-message','.font-user-message'];
     lines.push('','[Claude probe: marker counts]');
     for(const q of markerSelectors){
       const found=query(q);
       lines.push(q+' rendered='+found.length+' onScreen='+found.filter(screen).length);
       for(const e of found.slice(-3))lines.push(path(e,7));
     }
     const state=query('[aria-busy],[aria-live],[role="status"],[data-state],[data-is-streaming],[data-testid*="stop"],[data-testid*="send"]');
     lines.push('','[Claude probe: generation / send state] rendered='+state.length);
     for(const e of state.slice(-16))lines.push(path(e,5)+' / '+label(e));
     const content=query('p,pre,blockquote,li').filter(screen);
     lines.push('','[Claude probe: visible content structure] count='+content.length);
     for(const e of content.slice(-8))lines.push(path(e,9));
     claudeSummary='Claude editors='+editors.length+' | candidates='+candidates.length+' | stateCandidates='+state.length+' | '+markerSelectors.map(q=>q+'='+query(q).length).join(' | ');
     lines.push('','[Claude quick summary]',claudeSummary,'Selectors are hypotheses; no message contents or input values read in structure mode.');
   }
   if(!deep)navSection();

   const roots=section('document regions','main,[role="main"],[role="log"],[role="feed"],[data-hatch-chat-column],[data-thread-scroll-footer]',8,3);

   const markers='[data-message-author-role],[data-message-item],[data-content-search-unit-key],[data-talvt-turn-state],[data-hatch-assistant-message-body],[data-hatch-markdown-streaming]';
   const items=section('message and turn structures',markers,14,6);
   const inputs=section('input structures (no values)','textarea,[contenteditable="true"],[role="textbox"]',6,5);
   const controls='[data-composer-input],[data-composer-input-layout],[data-composer-trailing-controls],[data-hatch-composer-root],[data-hatch-composer-chrome]';
   section('composer regions',controls,8,3);
   const composerButtons=query('button,[role="button"]').filter(e=>e.closest(controls)||Array.from(e.attributes).some(a=>a.name.startsWith('data-composer-')));
   lines.push('','[composer controls] rendered='+composerButtons.length);
   for(const e of composerButtons.slice(-16))lines.push(path(e,4)+' / '+label(e)+' disabled='+Boolean(e.disabled||e.getAttribute('aria-disabled')==='true'));

   // Unknown chat UIs: structure only, bounded controls near visible input.
   if(location.hostname==='grok.com'||location.hostname==='www.grok.com'){
     lines.push('','[Grok probe: visible input surroundings]');
     for(const e of inputs.filter(screen).slice(0,3)){
       lines.push('editor: '+path(e,8));
       let a=e.parentElement;
       for(let depth=0;a&&depth<7;depth++,a=a.parentElement){
         const bs=Array.from(a.querySelectorAll('button,[role="button"]')).filter(x=>shown(x)&&screen(x));
         lines.push('ancestor '+(depth+1)+': '+tag(a)+' controls='+bs.length);
         if(bs.length>0){
           for(const x of bs.slice(0,12))lines.push(path(x,5)+' / '+label(x)+' disabled='+Boolean(x.disabled||x.getAttribute('aria-disabled')==='true'));
           if(bs.length>=2)break;
         }
       }
     }
     const generic=query('[data-message-id],[data-message-role],[data-role],[data-turn-id],[data-response-id],[data-testid*="message"],[data-testid*="response"],[data-testid*="chat"],article,[role="article"],[role="log"],[aria-live]');
     lines.push('','[Grok probe: possible conversation structures] rendered='+generic.length+' onScreen='+generic.filter(screen).length);
     for(const e of generic.slice(-18))lines.push(path(e,6));
     lines.push('Candidates only; no message content or form values read in structure mode.');
   }
   const stateSelector='[data-talvt-turn-state],[data-hatch-markdown-streaming],[aria-busy="true"],[data-composer-voice-start],[data-testid="stop-button"],[data-testid="stop-generating-button"],[data-testid="send-button"]';
   const stateEls=query(stateSelector);
   lines.push('','[state markers] rendered='+stateEls.length);
   for(const e of stateEls.slice(-14))lines.push(path(e,2)+' / '+label(e));
   const countKeys=['data-message-author-role','data-message-item','data-content-search-unit-key','data-talvt-turn-state','data-hatch-assistant-message-body','data-hatch-markdown-streaming','aria-busy'];
   const summary=countKeys.map(k=>{const a=query('['+k+']');const v=a.slice(-5).map(e=>{const x=e.getAttribute(k)||'';return !x?'present':stateValue(x)?x:'present';});return k+'='+a.length+(v.length?' ('+v.join(',')+')':'');}).concat(['inputs='+inputs.length,'composerButtons='+composerButtons.length,'controls='+composerButtons.map(e=>label(e)).filter(Boolean).slice(-8).join('; ')]).join(' | ');
   lines.push('','[state summary]',summary);
   const candidates=query('article,[role="article"],p,pre,blockquote,[data-testid],[data-message-item],[data-content-search-unit-key],[data-talvt-turn-state],[data-hatch-assistant-message-body],[data-hatch-markdown-streaming]');
   lines.push('','[document-wide content candidates] rendered='+candidates.length);
   for(const e of candidates.slice(deep?-5:-14))lines.push(path(e,4));
   if(deep){lines.push('','[DeepSeek navigation controls — compact]');for(const e of query(navSelector).filter(screen).slice(0,8))lines.push(details(e));}
   if(includeText){
     lines.push('','[visible test text fragments — review before sharing]');
     const excluded='script,style,noscript,textarea,input,select,button,[role="button"],[contenteditable="true"],[role="textbox"],nav,header,footer,aside,form,[role="navigation"],[role="dialog"],[data-copy-exclude],[aria-hidden="true"],.sr-only';
     const walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);
     const fragments=[];let n,scanned=0;
     while((n=walker.nextNode())&&scanned++<24000){
       const e=n.parentElement;if(!e||e.closest(excluded)||!shown(e)||!screen(e))continue;
       const text=clean(n.nodeValue);if(!text)continue;
       fragments.push({p:path(e,5),text:text.slice(0,350)});
       if(fragments.length>12)fragments.shift();
     }
     for(const v of fragments)lines.push(v.p+'\\n  TEXT: '+v.text);
     lines.push('Fragments='+fragments.length+' / bounded to on-screen text; not a transcript.');
   }
   lines.push('','No raw HTML, form values, cookies, storage, raw URL identifiers or network requests. Current document only; iframe/shadow content not inspected.');
   // Bound sections separately so the final state and text are not lost to a verbose early section.
   let out=[],used=0;
   for(const l of lines){let v=l.length>1100?l.slice(0,1100)+' [line truncated]':l;if(used+v.length>54000){out.push('[report truncated]');break;}out.push(v);used+=v.length+1;}
   return JSON.stringify({status:'ok',report:out.join('\\n'),summary:(deepSummary?deepSummary+' | '+summary:claudeSummary?claudeSummary+' | '+summary:summary).slice(0,3500)});
 }catch(e){return JSON.stringify({status:'script_error'});}
 """+"})()";}
}
