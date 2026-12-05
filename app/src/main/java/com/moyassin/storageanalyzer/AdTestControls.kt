package com.moyassin.storageanalyzer
import android.app.Activity
import android.os.SystemClock
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.*
import com.google.android.gms.ads.rewarded.*
import com.google.android.gms.ads.nativead.*

@Composable fun AdTestControls(tr:(String,String)->String){
    val ctx=LocalContext.current
    var message by remember{mutableStateOf("")}
    var last by remember{mutableStateOf(-120000L)}
    var loading by remember{mutableStateOf(false)}
    var native by remember{mutableStateOf<NativeAd?>(null)}
    var enabled by remember{mutableStateOf(false)}
    var active by remember{mutableStateOf(true)}
    DisposableEffect(Unit){active=true;onDispose{active=false}}
    DisposableEffect(native){val ad=native;onDispose{ad?.destroy()}}
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(tr("Development ads only. Real ad IDs and consent flow must be configured before publication.","إعلانات للتطوير فقط. يجب إعداد المعرفات الحقيقية والموافقة قبل النشر."))
        OutlinedButton(enabled=!loading,onClick={
            if(SystemClock.elapsedRealtime()-last<120000L){message=tr("Test frequency cap: two minutes","فاصل تجريبي دقيقتان");return@OutlinedButton}
            loading=true
            InterstitialAd.load(ctx,"ca-app-pub-3940256099942544/1033173712",AdRequest.Builder().build(),object:InterstitialAdLoadCallback(){
                override fun onAdLoaded(ad:InterstitialAd){loading=false;if(active&&ctx is Activity&&!ctx.isFinishing){last=SystemClock.elapsedRealtime();ad.show(ctx)}}
                override fun onAdFailedToLoad(error:LoadAdError){loading=false;message=tr("Ad unavailable","الإعلان غير متاح حاليًا")}
            })
        }){Text(tr("Test interstitial","تجربة إعلان ملء الشاشة"))}
        OutlinedButton(enabled=!loading,onClick={
            loading=true
            RewardedAd.load(ctx,"ca-app-pub-3940256099942544/5224354917",AdRequest.Builder().build(),object:RewardedAdLoadCallback(){
                override fun onAdLoaded(ad:RewardedAd){loading=false;if(active&&ctx is Activity&&!ctx.isFinishing)ad.show(ctx){message=tr("Test reward earned","تم الحصول على مكافأة تجريبية")}}
                override fun onAdFailedToLoad(error:LoadAdError){loading=false;message=tr("Ad unavailable","الإعلان غير متاح حاليًا")}
            })
        }){Text(tr("Test rewarded ad","تجربة إعلان المكافأة"))}
        OutlinedButton(enabled=!loading,onClick={
            enabled=!enabled
            if(enabled){loading=true;AdLoader.Builder(ctx,"ca-app-pub-3940256099942544/2247696110").forNativeAd{ad->loading=false;if(active&&enabled)native=ad else ad.destroy()}.withAdListener(object:AdListener(){override fun onAdFailedToLoad(e:LoadAdError){loading=false;message=tr("Ad unavailable","الإعلان غير متاح حاليًا")}}).build().loadAd(AdRequest.Builder().build())}else native=null
        }){Text(tr("Toggle test native ad","عرض أو إخفاء الإعلان المدمج التجريبي"))}
        native?.let{ad->AndroidView(factory={c->
            NativeAdView(c).apply{
                val layout=LinearLayout(c).apply{orientation=LinearLayout.VERTICAL;setPadding(16,8,16,8)}
                val badge=TextView(c).apply{text="Ad / إعلان"};val headline=TextView(c).apply{text=ad.headline;textSize=18f}
                val body=TextView(c).apply{text=ad.body.orEmpty()}
                val cta=TextView(c).apply{text=ad.callToAction.orEmpty()}
                val media=MediaView(c)
                layout.addView(badge);layout.addView(headline);layout.addView(media,LinearLayout.LayoutParams(-1,200));layout.addView(body);layout.addView(cta)
                addView(layout);headlineView=headline;bodyView=body;callToActionView=cta;mediaView=media;ad.mediaContent?.let{media.mediaContent=it};setNativeAd(ad)
            }
        },modifier=Modifier.fillMaxWidth())}
        if(message.isNotBlank())Text(message)
    }
}
