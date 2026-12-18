package de.ttn.akkumonitor;
import android.app.Activity;
import android.appwidget.*;
import android.content.Intent;
public class WidgetSetup extends Activity {
    protected void onResume(){
        super.onResume();int id=getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
        AppWidgetProviderInfo info=AppWidgetManager.getInstance(this).getAppWidgetInfo(id);
        if(info!=null&&getPackageName().equals(info.provider.getPackageName())){
            Widgets.refresh(this);WidgetLive.ensure(this);
            setResult(RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id));
        }else setResult(RESULT_CANCELED);
        finish();
    }
}