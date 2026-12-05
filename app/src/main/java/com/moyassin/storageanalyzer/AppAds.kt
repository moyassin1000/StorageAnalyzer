package com.moyassin.storageanalyzer

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.widget.Button as AndroidButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.*
import com.google.android.gms.ads.rewarded.*
import com.google.android.gms.ads.nativead.*
import com.google.android.ump.*
import kotlinx.coroutines.delay

/** One activity-scoped controller. No request is sent in a production build before UMP allows it. */
class AppAds(private val activity:Activity){
    var ready by mutableStateOf(false);private set
    var privacyRequired by mutableStateOf(false);private set
    var consentStatus by mutableStateOf("idle");private set
    var rewardedReady by mutableStateOf(false);private set
    var pausedUntil by mutableLongStateOf(0L);private set
    private var active=false
    private var generation=0
    private var initialized=false
    private var initializing=false
    private var interstitial:InterstitialAd?=null
    private var rewarded:RewardedAd?=null
    private var loadingInterstitial=false
    private var loadingReward=false
    private var lastFullScreen=SystemClock.elapsedRealtime()
    private var reviews=0
    private val consent=UserMessagingPlatform.getConsentInformation(activity)
    val production get()=BuildConfig.ADMOB_LIVE
    val bannerId get()=BuildConfig.ADMOB_BANNER
    val nativeId get()=BuildConfig.ADMOB_NATIVE
    fun allowed()=active&&ready&&(!production||consent.canRequestAds())&&SystemClock.elapsedRealtime()>=pausedUntil&&!activity.isFinishing&&!activity.isDestroyed
    fun configure(enabled:Boolean){
        if(active==enabled&&enabled)return
        active=enabled;generation++;ready=false;interstitial=null;rewarded=null;rewardedReady=false;loadingInterstitial=false;loadingReward=false
        if(!enabled)return
        val token=generation
        consentStatus="checking"
        if(!production){consentStatus="test";initialize(token);return}
        consent.requestConsentInfoUpdate(activity,ConsentRequestParameters.Builder().build(),{
            if(token==generation&&active){
                privacyRequired=consent.privacyOptionsRequirementStatus==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity){error->
                    if(token==generation&&active){consentStatus=if(error==null)"checked" else "unavailable";if(consent.canRequestAds())initialize(token)}
                }
            }
        },{_->if(token==generation&&active){consentStatus="unavailable";privacyRequired=consent.privacyOptionsRequirementStatus==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
            // Existing valid consent can be used after a failed refresh, as recommended by UMP.
            if(consent.canRequestAds())initialize(token)
        }})
    }
    private fun initialize(token:Int){
        if(token!=generation||!active||production&&!consent.canRequestAds())return
        if(initialized){ready=true;preload();return}
        if(initializing)return
        initializing=true
        MobileAds.initialize(activity){
            activity.runOnUiThread{
                initialized=true;initializing=false
                if(active&&(!production||consent.canRequestAds())){ready=true;preload()}
            }
        }
    }
    fun privacy(){
        if(!production||!active||!privacyRequired)return
        ready=false;generation++;interstitial=null;rewarded=null;rewardedReady=false;loadingInterstitial=false;loadingReward=false
        val token=generation
        UserMessagingPlatform.showPrivacyOptionsForm(activity){error->
            if(active&&generation==token){consentStatus=if(error==null)"checked" else "unavailable";if(consent.canRequestAds())initialize(token)}
        }
    }
    fun preload(){
        if(!allowed())return
        val token=generation
        if(interstitial==null&&!loadingInterstitial){
            loadingInterstitial=true
            InterstitialAd.load(activity,BuildConfig.ADMOB_INTERSTITIAL,AdRequest.Builder().build(),object:InterstitialAdLoadCallback(){
                override fun onAdLoaded(ad:InterstitialAd){if(token==generation){loadingInterstitial=false;if(allowed())interstitial=ad}}
                override fun onAdFailedToLoad(error:LoadAdError){if(token==generation)loadingInterstitial=false}
            })
        }
        if(rewarded==null&&!loadingReward){
            loadingReward=true
            RewardedAd.load(activity,BuildConfig.ADMOB_REWARDED,AdRequest.Builder().build(),object:RewardedAdLoadCallback(){
                override fun onAdLoaded(ad:RewardedAd){if(token==generation){loadingReward=false;if(allowed()){rewarded=ad;rewardedReady=true}}}
                override fun onAdFailedToLoad(error:LoadAdError){if(token==generation)loadingReward=false}
            })
        }
    }
    /** Called only by explicit Finish review, after navigation away from completed analysis. */
    fun finishReview(){
        reviews++
        if(!allowed()||reviews<2||SystemClock.elapsedRealtime()-lastFullScreen<180000){preload();return}
        val ad=interstitial?:return
        interstitial=null;reviews=0;lastFullScreen=SystemClock.elapsedRealtime()
        ad.fullScreenContentCallback=object:FullScreenContentCallback(){
            override fun onAdDismissedFullScreenContent(){preload()}
            override fun onAdFailedToShowFullScreenContent(error:AdError){preload()}
        }
        ad.show(activity)
    }
    fun watchReward(){
        if(!allowed())return
        val ad=rewarded?:run{preload();return}
        rewarded=null;rewardedReady=false;lastFullScreen=SystemClock.elapsedRealtime()
        ad.fullScreenContentCallback=object:FullScreenContentCallback(){
            override fun onAdDismissedFullScreenContent(){preload()}
            override fun onAdFailedToShowFullScreenContent(error:AdError){preload()}
        }
        // Reward is non-transferable and confined to this app. No core feature is locked.
        ad.show(activity){pausedUntil=SystemClock.elapsedRealtime()+15*60*1000L;interstitial=null;rewarded=null;rewardedReady=false}
    }
    fun resumeIfDue(){if(pausedUntil>0&&SystemClock.elapsedRealtime()>=pausedUntil){pausedUntil=0L;preload()}}
    fun destroy(){configure(false)}
}

@Composable fun rememberAppAds(enabled:Boolean):AppAds{
    val activity=LocalContext.current as Activity
    val ads=remember(activity){AppAds(activity)}
    LaunchedEffect(enabled){ads.configure(enabled)}
    DisposableEffect(ads){onDispose{ads.destroy()}}
    LaunchedEffect(ads,ads.pausedUntil){
        val remaining=ads.pausedUntil-SystemClock.elapsedRealtime()
        if(remaining>0)delay(remaining)
        ads.resumeIfDue();ads.preload()
    }
    return ads
}
@Composable fun ManagedBanner(ads:AppAds,tr:(String,String)->String){
    if(!ads.allowed())return
    val ctx=LocalContext.current
    BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
        val width=maxWidth.value.toInt().coerceAtLeast(1)
        val view=remember(width,ads.bannerId){AdView(ctx).apply{setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(ctx,width));adUnitId=ads.bannerId}}
        var loaded by remember(view){mutableStateOf(false)}
        DisposableEffect(view){
            view.adListener=object:AdListener(){override fun onAdLoaded(){loaded=true};override fun onAdFailedToLoad(error:LoadAdError){loaded=false}}
            view.loadAd(AdRequest.Builder().build())
            onDispose{view.destroy()}
        }
        Column(horizontalAlignment=Alignment.CenterHorizontally){
            if(loaded)Text(tr("Advertisement","إعلان"),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            AndroidView(factory={view},modifier=if(loaded)Modifier.fillMaxWidth() else Modifier.size(0.dp))
        }
    }
}
@Composable fun ManagedNative(ads:AppAds,tr:(String,String)->String){
    if(!ads.allowed())return
    val ctx=LocalContext.current
    var ad by remember{mutableStateOf<NativeAd?>(null)}
    DisposableEffect(ads.nativeId){
        var active=true
        AdLoader.Builder(ctx,ads.nativeId).forNativeAd{value->if(active){ad?.destroy();ad=value}else value.destroy()}.build().loadAd(AdRequest.Builder().build())
        onDispose{active=false;ad?.destroy();ad=null}
    }
    ad?.let{value->
        Card(Modifier.fillMaxWidth()){
            key(value){AndroidView(factory={c->NativeAdView(c).apply{
                val content=LinearLayout(c).apply{orientation=LinearLayout.VERTICAL;setPadding(16,12,16,12)}
                val attribution=TextView(c).apply{text=tr("Advertisement","إعلان")}
                val headline=TextView(c).apply{text=value.headline;textSize=18f}
                val body=TextView(c).apply{text=value.body.orEmpty()}
                val media=MediaView(c)
                val cta=AndroidButton(c).apply{text=value.callToAction.orEmpty()}
                content.addView(attribution);content.addView(headline);content.addView(media,LinearLayout.LayoutParams(-1,240));content.addView(body);content.addView(cta)
                addView(content);headlineView=headline;bodyView=body;mediaView=media;callToActionView=cta;value.mediaContent?.let{media.mediaContent=it};setNativeAd(value)
            }},modifier=Modifier.fillMaxWidth())}
        }
    }
}
@Composable fun AdPreferences(ads:AppAds,enabled:Boolean,onToggle:(Boolean)->Unit,tr:(String,String)->String){
    var now by remember{mutableLongStateOf(SystemClock.elapsedRealtime())}
    LaunchedEffect(ads.pausedUntil){while(ads.pausedUntil>SystemClock.elapsedRealtime()){now=SystemClock.elapsedRealtime();delay(1000)};now=SystemClock.elapsedRealtime();ads.preload()}
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(tr("Advertising & privacy","الإعلانات والخصوصية"),style=MaterialTheme.typography.titleMedium)
        if(!ads.production){
            Row(verticalAlignment=Alignment.CenterVertically){Text(tr("Enable AdMob test ads","تشغيل إعلانات AdMob التجريبية"),Modifier.weight(1f));Switch(checked=enabled,onCheckedChange=onToggle)}
            Text(tr("Test units only. Production IDs are configured at build time.","معرفات تجريبية فقط. تُضبط المعرفات التجارية عند البناء."))
        }else Text(tr("Ads respect your privacy choices. Essential tools remain free.","تخضع الإعلانات لاختيارات الخصوصية. الأدوات الأساسية مجانية."))
        if(ads.privacyRequired)OutlinedButton(onClick={ads.privacy()}){Text(tr("Manage ad privacy","إدارة خصوصية الإعلانات"))}
        if(ads.pausedUntil>now)Text(tr("Ads paused for ${(ads.pausedUntil-now+59999)/60000} minutes","الإعلانات متوقفة لمدة ${(ads.pausedUntil-now+59999)/60000} دقيقة"))
        else if(ads.ready){
            OutlinedButton(enabled=ads.rewardedReady,onClick={ads.watchReward()},modifier=Modifier.fillMaxWidth()){Text(tr("Watch optional ad • Pause ads for 15 minutes","إعلان اختياري • إيقاف الإعلانات 15 دقيقة"))}
            if(!ads.rewardedReady)TextButton(onClick={ads.preload()}){Text(tr("Refresh ad availability","تحديث توفر الإعلان"))}
        }
        if(ads.consentStatus=="unavailable")Text(tr("Privacy service unavailable. Ads may be unavailable.","خدمة الخصوصية غير متاحة. قد لا تظهر الإعلانات."))
    }
}
