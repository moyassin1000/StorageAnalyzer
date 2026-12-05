package com.moyassin.storageanalyzer
import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.android.billingclient.api.*
import com.google.android.ump.*

/** Read-only catalogue preparation. Never starts a purchase until production product and verification are configured. */
@Composable fun CommercialSettings(tr:(String,String)->String){
    val ctx=LocalContext.current
    var info by remember{mutableStateOf("")}
    var client by remember{mutableStateOf<BillingClient?>(null)}
    DisposableEffect(Unit){onDispose{client?.endConnection()}}
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(tr("Premium • commercial preparation","Premium • تجهيز تجاري"),style=MaterialTheme.typography.titleMedium)
        Text(tr("Payments are disabled in this build. Premium will remove advertising after verified entitlement.","الدفع معطل في هذه النسخة. ستزيل النسخة المدفوعة الإعلانات بعد التحقق من الاستحقاق."))
        OutlinedButton(onClick={
            client?.endConnection()
            val c=BillingClient.newBuilder(ctx).setListener{_,_->}.enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()).build()
            client=c
            c.startConnection(object:BillingClientStateListener{
                override fun onBillingServiceDisconnected(){info=tr("Play Billing disconnected","تم قطع اتصال Play Billing")}
                override fun onBillingSetupFinished(result:BillingResult){
                    if(result.responseCode!=BillingClient.BillingResponseCode.OK){info=tr("Play Billing unavailable","خدمة الدفع غير متاحة");return}
                    val p=QueryProductDetailsParams.Product.newBuilder().setProductId("storage_premium").setProductType(BillingClient.ProductType.INAPP).build()
                    c.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(listOf(p)).build()){r,products->
                        info=if(r.responseCode==BillingClient.BillingResponseCode.OK&&products.productDetailsList.isNotEmpty())tr("Catalogue available; checkout disabled","المنتج متاح؛ الشراء معطل")else tr("No configured premium product","لا يوجد منتج Premium مُعد")
                    }
                }
            })
        }){Text(tr("Check Play Billing catalogue","فحص كتالوج Play Billing"))}
        OutlinedButton(onClick={
            val a=ctx as? Activity?:return@OutlinedButton
            val consent=UserMessagingPlatform.getConsentInformation(a)
            consent.requestConsentInfoUpdate(a,ConsentRequestParameters.Builder().build(),{
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(a){error->info=if(error!=null)tr("Consent unavailable","تعذر تحديث الموافقة") else tr("Consent status refreshed","تم تحديث حالة الموافقة")}
            },{error->info=tr("Consent unavailable","تعذر تحديث الموافقة")})
        }){Text(tr("Refresh ad privacy consent","تحديث موافقة خصوصية الإعلانات"))}
        OutlinedButton(onClick={val a=ctx as? Activity?:return@OutlinedButton;UserMessagingPlatform.showPrivacyOptionsForm(a){error->info=if(error!=null)tr("Consent unavailable","تعذر تحديث الموافقة") else tr("Privacy options closed","تم إغلاق خيارات الخصوصية")}}){Text(tr("Ad privacy options","خيارات خصوصية الإعلانات"))}
        if(info.isNotBlank())Text(info)
    }
}
