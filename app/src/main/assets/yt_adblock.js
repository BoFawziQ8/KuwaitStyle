(function(){try{
if(window.__ksAdBlock)return;window.__ksAdBlock=1;
var st=document.getElementById('ksAdCss');
if(!st){
  st=document.createElement('style');st.id='ksAdCss';
  st.textContent='.ytp-ad-module,.ytp-ad-overlay-slot,.ytp-ad-overlay-container,.ytp-ad-image-overlay,.ytp-ad-player-overlay,.ytp-ad-player-overlay-layout,.ytp-ad-progress-list,.ytp-ad-preview-container,.ytp-ad-text-overlay,.ytp-ad-badge,.video-ads{display:none!important;visibility:hidden!important}';
  (document.head||document.documentElement).appendChild(st);
}
var SEL='ytm-promoted-sparkles-web-renderer,ytm-companion-ad-renderer,ytm-companion-slot-renderer,ytm-promoted-video-renderer,ytm-in-feed-ad-layout-renderer,ytm-masthead-ad-v3-renderer,ytm-banner-promo-renderer,ytm-mealbar-promo-renderer,ytm-statement-banner-renderer,ytm-display-ad-renderer,ytm-brand-video-shelf-renderer,ytm-brand-video-singleton-renderer,ytm-player-legacy-desktop-watch-ads-renderer,ytm-ad-slot-renderer,ad-slot-renderer';
var H={m:0,wm:false,r:0,wr:1};
function hide(){
  var els=document.querySelectorAll(SEL);
  for(var i=0;i<els.length;i++){
    var e=els[i];if(e.__ksH)continue;e.__ksH=1;
    e.style.setProperty('display','none','important');
    var p=e.parentElement;
    for(var k=0;k<4&&p&&p.nodeType===1;k++){
      var tn=(p.tagName||'').toLowerCase();
      if(tn==='body'||tn==='html')break;
      if(tn==='ytm-rich-item-renderer'||tn==='ytm-video-with-context-renderer'||tn==='ytm-rich-section-renderer'){p.style.setProperty('display','none','important');break;}
      p=p.parentElement;
    }
  }
}
function isAd(){
  var p=document.querySelector('.html5-video-player');
  return !!(p&&(p.classList.contains('ad-showing')||p.classList.contains('ad-interrupting')));
}
function tick(){
  try{
    hide();
    var b=document.querySelector('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button,.ytp-ad-skip-button-container button,.ytp-ad-survey-answer-button');
    if(b){try{b.click();}catch(e){}}
    var c=document.querySelector('.ytp-ad-overlay-close-button,.ytp-ad-overlay-close-container');
    if(c){try{c.click();}catch(e){}}
    if(isAd()){
      var v=document.querySelector('video');
      if(v){
        if(!H.m){H.m=1;H.wm=!!v.muted;try{v.muted=true;}catch(e){}}
        if(!H.r){H.r=1;try{H.wr=v.playbackRate||1;v.playbackRate=16;}catch(e){}}
        var d=v.duration;
        if(isFinite(d)&&d>0){try{if((v.currentTime||0)<d-0.3)v.currentTime=d;}catch(e){}}
        try{if(v.paused){var pr=v.play();if(pr&&pr.catch)pr.catch(function(){});}}catch(e){}
      }
    }else if(H.m||H.r){
      var v2=document.querySelector('video');
      if(H.m){H.m=0;if(v2){try{v2.muted=H.wm;}catch(e){}}}
      if(H.r){H.r=0;if(v2){try{v2.playbackRate=H.wr||1;}catch(e){}}}
    }
  }catch(e){}
}
setInterval(tick,250);tick();
}catch(e){}})()
