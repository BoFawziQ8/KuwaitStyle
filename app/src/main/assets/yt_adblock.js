(function(){try{
if(window.__ksAdBlock){try{if(window.__ksAdBlock.tick)window.__ksAdBlock.tick();}catch(e){}return;}
var HN=(location&&location.hostname)||'';
if(!/(^|\.)youtube\.com$|(^|\.)youtu\.be$/i.test(HN))return;
var AB=window.__ksAdBlock={v:3,tick:null};

/* 1) CSS: hide every player ad layer and feed/banner ad element */
var CSS='.ytp-ad-module,.ytp-ad-overlay-slot,.ytp-ad-overlay-container,.ytp-ad-image-overlay,'
 +'.ytp-ad-player-overlay,.ytp-ad-player-overlay-layout,.ytp-ad-progress-list,.ytp-ad-preview-container,'
 +'.ytp-ad-text-overlay,.ytp-ad-badge,.ytp-ad-simple-ad-badge,.ytp-ad-duration-remaining,.ytp-ad-action-interstitial,'
 +'.ytp-ad-player-overlay-instream-info,.ytp-ad-progress,.ytp-ad-persistent-progress-bar-container,'
 +'.ytp-ad-skip-button-container,.video-ads{display:none!important;visibility:hidden!important}'
 +'ytm-promoted-sparkles-web-renderer,ytm-promoted-sparkles-text-search-renderer,ytm-companion-ad-renderer,'
 +'ytm-companion-slot-renderer,ytm-promoted-video-renderer,ytm-compact-promoted-video-renderer,'
 +'ytm-in-feed-ad-layout-renderer,ytm-masthead-ad-v3-renderer,ytm-banner-promo-renderer,ytm-statement-banner-renderer,'
 +'ytm-mealbar-promo-renderer,ytm-display-ad-renderer,ytm-brand-video-shelf-renderer,ytm-brand-video-singleton-renderer,'
 +'ytm-player-legacy-desktop-watch-ads-renderer,ytm-ad-slot-renderer,ad-slot-renderer,ytm-carousel-ad-renderer,'
 +'ytm-search-pyv-renderer{display:none!important;visibility:hidden!important}';
function css(){
  try{
    var st=document.getElementById('ksAdCss');
    if(!st){
      st=document.createElement('style');st.id='ksAdCss';st.textContent=CSS;
      var par=document.head||document.documentElement;
      if(par)par.appendChild(st);else return;
    }
  }catch(e){}
}
css();
try{document.addEventListener('DOMContentLoaded',css,false);}catch(e){}

/* 2) JSON sanitizer: remove ad breaks and ad cards from every YouTube API answer */
var K={};
(function(){
  var a=['adPlacements','playerAds','adSlots','adBreakHeartbeatParams','adSlotRenderer',
    'promotedSparklesWebRenderer','promotedSparklesTextSearchRenderer','compactPromotedVideoRenderer',
    'promotedVideoRenderer','displayAdRenderer','bannerPromoRenderer','statementBannerRenderer',
    'mealbarPromoRenderer','brandVideoShelfRenderer','brandVideoSingletonRenderer','inFeedAdLayoutRenderer',
    'carouselAdRenderer','searchPyvRenderer','playerLegacyDesktopWatchAdsRenderer','adsEngagementPanelRenderer'];
  for(var i=0;i<a.length;i++)K[a[i]]=1;
})();
var ADRE=/adPlacements|playerAds|adSlots|adBreakHeartbeatParams|adSlotRenderer|promotedSparkles|promotedVideoRenderer|compactPromotedVideoRenderer|displayAdRenderer|bannerPromoRenderer|statementBannerRenderer|mealbarPromoRenderer|brandVideoShelfRenderer|brandVideoSingletonRenderer|inFeedAdLayoutRenderer|carouselAdRenderer|searchPyvRenderer|playerLegacyDesktopWatchAdsRenderer|adsEngagementPanelRenderer/;
function prune(root){
  try{
    if(!root||typeof root!=='object')return;
    var stack=[root],guard=0;
    while(stack.length&&guard++<300000){
      var o=stack.pop();
      if(Object.prototype.toString.call(o)==='[object Array]'){
        for(var i=0;i<o.length;i++){var av=o[i];if(av&&typeof av==='object')stack.push(av);}
        continue;
      }
      for(var k in o){
        if(!Object.prototype.hasOwnProperty.call(o,k))continue;
        if(K[k]===1){
          try{delete o[k];}catch(e){try{o[k]=undefined;}catch(e2){}}
        }else{
          var w=o[k];if(w&&typeof w==='object')stack.push(w);
        }
      }
    }
  }catch(e){}
}
function cleanText(t){
  try{
    if(typeof t==='string'&&ADRE.test(t)){var o=JSON.parse(t);prune(o);return JSON.stringify(o);}
  }catch(e){}
  return t;
}

/* 3) Hook the globals embedded in the HTML (first player response / first page data) */
function hook(name){
  try{
    var d=Object.getOwnPropertyDescriptor(window,name);
    if(d&&d.get&&d.get.__ks)return;
    var val;
    try{val=window[name];}catch(e){}
    if(val&&typeof val==='object')prune(val);
    var st=function(v){try{prune(v);}catch(e){}val=v;};
    st.__ks=1;
    Object.defineProperty(window,name,{configurable:true,enumerable:true,get:function(){return val;},set:st});
  }catch(e){}
}
hook('ytInitialPlayerResponse');hook('ytInitialData');hook('ytInitialReelWatchSequenceResponse');
hook('ytInitialReelWatchEndpoint');hook('ytInitialGuideData');

/* 4) Hook JSON.parse (catches every JSON answer parsed by the page) */
try{
  var jp=JSON.parse;
  if(jp&&!jp.__ks){
    var np=function(s,r){var o=jp.apply(this,arguments);try{if(typeof s==='string'&&ADRE.test(s))prune(o);}catch(e){}return o;};
    np.__ks=1;
    JSON.parse=np;
  }
}catch(e){}

/* 5) Hook fetch: clean innertube answers, answer ad_break with an empty JSON */
function isApi(u){return typeof u==='string'&&u.indexOf('/youtubei/v1/')>=0;}
function isAdBreak(u){return typeof u==='string'&&u.indexOf('/youtubei/v1/player/ad_break')>=0;}
try{
  if(typeof window.fetch==='function'&&!window.fetch.__ks){
    var of=window.fetch;
    var nf=function(input,init){
      var u='';
      try{u=typeof input==='string'?input:(input&&typeof input.url==='string'?input.url:'');}catch(e){}
      var p=of.apply(this,arguments);
      try{
        if(isAdBreak(u)){
          return p.then(function(){return new Response('{}',{status:200,headers:{'Content-Type':'application/json'}});},function(){return new Response('{}',{status:200,headers:{'Content-Type':'application/json'}});});
        }
        if(isApi(u)){
          return p.then(function(resp){
            try{
              if(!resp)return resp;
              var ot=resp.text&&resp.text.bind(resp);
              if(ot){try{resp.text=function(){return ot().then(function(t){return cleanText(t);});};}catch(e){}}
              var oj=resp.json&&resp.json.bind(resp);
              if(oj){try{resp.json=function(){return oj().then(function(o){try{prune(o);}catch(e){}return o;});};}catch(e){}}
            }catch(e){}
            return resp;
          });
        }
      }catch(e){}
      return p;
    };
    nf.__ks=1;window.fetch=nf;
  }
}catch(e){}

/* 6) Hook XMLHttpRequest: clean innertube answers as soon as they arrive */
try{
  var XP=XMLHttpRequest&&XMLHttpRequest.prototype;
  if(XP&&XP.open&&!XP.open.__ks){
    var xo=XP.open,xs=XP.send;
    var pd=function(p,n){try{return Object.getOwnPropertyDescriptor(p,n);}catch(e){return null;}};
    var RT=pd(XP,'responseText'),RS=pd(XP,'response');
    var no=function(m,u){try{this.__ksU=typeof u==='string'?u:(u&&u.toString?u.toString():'');}catch(e){}return xo.apply(this,arguments);};
    no.__ks=1;XP.open=no;
    var ns=function(){
      var x=this,u='';
      try{u=this.__ksU||'';}catch(e){}
      try{
        if(isApi(u)||isAdBreak(u)){
          var ab=isAdBreak(u);
          if(RT&&RT.get){
            Object.defineProperty(x,'responseText',{configurable:true,get:function(){
              var t;
              try{t=RT.get.call(x);}catch(e){return '';}
              try{
                if(x.readyState!==4)return t;
                if(ab)return '{}';
                if(typeof t==='string'&&ADRE.test(t)){if(x.__ksC==null)x.__ksC=cleanText(t);return x.__ksC;}
              }catch(e){}
              return t;
            }});
          }
          if(RS&&RS.get){
            Object.defineProperty(x,'response',{configurable:true,get:function(){
              var rt='';
              try{rt=x.responseType||'';}catch(e){}
              if(rt==='arraybuffer'||rt==='blob'||rt==='document'){try{return RS.get.call(x);}catch(e){return null;}}
              try{
                if(x.readyState!==4)return RS.get.call(x);
                if(rt==='json'){
                  if(ab)return {};
                  var o=RS.get.call(x);prune(o);return o;
                }
              }catch(e){}
              var t2='';
              try{t2=x.responseText;}catch(e){}
              return t2;
            }});
          }
        }
      }catch(e){}
      return xs.apply(this,arguments);
    };
    XP.send=ns;
  }
}catch(e){}

/* 7) DOM cleanup + skip/mute/seek for any ad that still manages to start */
var SEL='ytm-promoted-sparkles-web-renderer,ytm-promoted-sparkles-text-search-renderer,ytm-companion-ad-renderer,ytm-companion-slot-renderer,ytm-promoted-video-renderer,ytm-compact-promoted-video-renderer,ytm-in-feed-ad-layout-renderer,ytm-masthead-ad-v3-renderer,ytm-banner-promo-renderer,ytm-mealbar-promo-renderer,ytm-statement-banner-renderer,ytm-display-ad-renderer,ytm-brand-video-shelf-renderer,ytm-brand-video-singleton-renderer,ytm-player-legacy-desktop-watch-ads-renderer,ytm-ad-slot-renderer,ad-slot-renderer,ytm-carousel-ad-renderer,ytm-search-pyv-renderer';
var ST={m:0,wm:false,r:0,wr:1};
function hide(){
  try{
    var els=document.querySelectorAll(SEL);
    for(var i=0;i<els.length;i++){
      var e=els[i];if(e.__ksH)continue;e.__ksH=1;
      try{e.style.setProperty('display','none','important');}catch(x){}
      var p=e.parentElement;
      for(var k=0;k<4&&p&&p.nodeType===1;k++){
        var tn=(p.tagName||'').toLowerCase();
        if(tn==='body'||tn==='html')break;
        if(tn==='ytm-rich-item-renderer'||tn==='ytm-video-with-context-renderer'||tn==='ytm-rich-section-renderer'){try{p.style.setProperty('display','none','important');}catch(x){}break;}
        p=p.parentElement;
      }
    }
  }catch(e){}
}
function isAd(){
  try{
    var p=document.querySelector('.html5-video-player');
    return !!(p&&(p.classList.contains('ad-showing')||p.classList.contains('ad-interrupting')));
  }catch(e){return false;}
}
function tick(){
  try{
    hide();
    if(!document.getElementById('ksAdCss'))css();
    var bb=document.querySelectorAll('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button,.ytp-ad-skip-button-container button,.ytp-ad-survey-answer-button,[class*="ytp-ad-skip-button"]');
    for(var i=0;i<bb.length;i++){try{bb[i].click();}catch(e){}}
    var cc=document.querySelectorAll('.ytp-ad-overlay-close-button,.ytp-ad-overlay-close-container');
    for(var j=0;j<cc.length;j++){try{cc[j].click();}catch(e){}}
    if(isAd()){
      var v=document.querySelector('video');
      if(v){
        if(!ST.m){ST.m=1;ST.wm=!!v.muted;try{v.muted=true;}catch(e){}}
        if(!ST.r){ST.r=1;try{ST.wr=v.playbackRate||1;v.playbackRate=16;}catch(e){}}
        var d=v.duration;
        if(isFinite(d)&&d>0){try{if((v.currentTime||0)<d-0.3)v.currentTime=d;}catch(e){}}
        try{if(v.paused){var pr=v.play();if(pr&&pr.catch)pr.catch(function(){});}}catch(e){}
      }
    }else if(ST.m||ST.r){
      var v2=document.querySelector('video');
      if(ST.m){ST.m=0;if(v2){try{v2.muted=ST.wm;}catch(e){}}}
      if(ST.r){ST.r=0;if(v2){try{v2.playbackRate=ST.wr||1;}catch(e){}}}
    }
  }catch(e){}
}
AB.tick=tick;
try{
  document.addEventListener('yt-navigate-finish',function(){try{tick();}catch(e){}},true);
  document.addEventListener('yt-page-data-updated',function(){try{tick();}catch(e){}},true);
}catch(e){}
setInterval(tick,250);tick();
}catch(e){}})()
