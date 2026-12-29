package com.example.boxes;
import android.app.PendingIntent; import android.app.assist.AssistStructure; import android.app.slice.Slice; import android.content.Intent; import android.os.CancellationSignal; import android.service.autofill.*; import android.util.Log; import android.view.autofill.*; import android.widget.RemoteViews; import android.widget.inline.InlinePresentationSpec;
import androidx.autofill.inline.UiVersions; import androidx.autofill.inline.v1.InlineSuggestionUi;
/** Offers a made-up code, the way a phone's autofill does. */
public class Fill extends AutofillService {
    AutofillId id;
    void look(AssistStructure.ViewNode n) { if (n.isFocused() && n.getAutofillId() != null) id = n.getAutofillId(); for (int i = 0; i < n.getChildCount(); i++) look(n.getChildAt(i)); }
    @Override public void onFillRequest(FillRequest r, CancellationSignal c, FillCallback cb) {
        try {
            AssistStructure s = r.getFillContexts().get(r.getFillContexts().size() - 1).getStructure(); id = null;
            for (int i = 0; i < s.getWindowNodeCount(); i++) look(s.getWindowNodeAt(i).getRootViewNode());
            android.view.inputmethod.InlineSuggestionsRequest q = r.getInlineSuggestionsRequest();
            Log.i("BOX", "fill asked, box " + (id != null) + ", keyboard row " + (q != null));
            if (id == null) { cb.onSuccess(null); return; }
            RemoteViews v = new RemoteViews(getPackageName(), android.R.layout.simple_list_item_1); v.setTextViewText(android.R.id.text1, "482913");
            Dataset.Builder d = new Dataset.Builder(v);
            if (q != null) {
                InlinePresentationSpec spec = q.getInlinePresentationSpecs().get(0);
                Log.i("BOX", "style ok " + UiVersions.getVersions(spec.getStyle()).contains(UiVersions.INLINE_UI_VERSION_1));
                PendingIntent p = PendingIntent.getActivity(this, 0, new Intent(this, Box.class).putExtra("k", "x"), PendingIntent.FLAG_IMMUTABLE);
                Slice sl = InlineSuggestionUi.newContentBuilder(p).setTitle("482913").setSubtitle("From Messages").build().getSlice();
                d.setValue(id, AutofillValue.forText("482913"), v, new InlinePresentation(sl, spec, false));
            } else d.setValue(id, AutofillValue.forText("482913"), v);
            cb.onSuccess(new FillResponse.Builder().addDataset(d.build()).build());
        } catch (Throwable t) { Log.e("BOX", "fill", t); cb.onFailure("" + t); }
    }
    @Override public void onSaveRequest(SaveRequest r, SaveCallback cb) { cb.onSuccess(); }
}
