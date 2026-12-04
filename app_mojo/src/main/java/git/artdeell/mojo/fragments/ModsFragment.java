package git.artdeell.mojo.fragments;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import git.artdeell.mojo.R;
import git.artdeell.mojo.flame.ModrinthClient;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ModsFragment extends Fragment {
    public static final String TAG = "ModsFragment";
    private static final String[] BOOST = {"sodium", "lithium", "ferrite-core", "entityculling", "immediatelyfast", "modernfix", "iris"};
    private static final LruCache<String, Bitmap> ICONS = new LruCache<>(80);
    private static final Pattern MC_VERSION = Pattern.compile("\\b(1\\.\\d{1,2}(?:\\.\\d{1,2})?)\\b");

    private final ExecutorService io = Executors.newFixedThreadPool(3);
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<ModrinthClient.Hit> hits = new ArrayList<>();
    private final java.util.Set<String> busy = new java.util.HashSet<>();
    private final java.util.Set<String> done = new java.util.HashSet<>();
    private Adapter adapter;
    private TextView status;
    private EditText search;
    private Button tabMod, tabPack, tabShader;
    private String type = "mod", gameVersion = "", loader = "";
    private File gameDir;
    private int seq;

    public ModsFragment() {
        super(R.layout.fragment_mods);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        status = view.findViewById(R.id.mods_status);
        search = view.findViewById(R.id.mods_search);
        tabMod = view.findViewById(R.id.mods_tab_mod);
        tabPack = view.findViewById(R.id.mods_tab_pack);
        tabShader = view.findViewById(R.id.mods_tab_shader);
        TextView label = view.findViewById(R.id.mods_instance);

        Instance inst = Instances.loadSelectedInstance();
        if (inst != null) {
            gameVersion = git.artdeell.mojo.flame.FlameInstanceInfo.gameVersion(inst);
            loader = git.artdeell.mojo.flame.FlameInstanceInfo.loader(inst);
            gameDir = inst.getGameDirectory();
            label.setText((inst.name == null || inst.name.isEmpty() ? "Unnamed" : inst.name) + "  |  " + (gameVersion.isEmpty() ? "?" : gameVersion)
                    + (loader.isEmpty() ? "  |  vanilla" : "  |  " + loader));
        } else {
            label.setText(R.string.flame_no_instance_sel);
        }

        adapter = new Adapter();
        ListView list = view.findViewById(R.id.mods_list);
        list.setAdapter(adapter);

        tabMod.setOnClickListener(v -> setType("mod"));
        tabPack.setOnClickListener(v -> setType("resourcepack"));
        tabShader.setOnClickListener(v -> setType("shader"));
        search.setOnEditorActionListener((tv, action, ev) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH) { runSearch(); return true; }
            return false;
        });
        view.findViewById(R.id.mods_boost).setOnClickListener(v -> boost());
        highlightTabs();
        runSearch();
    }

    private void setType(String t) {
        type = t;
        highlightTabs();
        runSearch();
    }

    private void highlightTabs() {
        tabMod.setBackgroundResource(type.equals("mod") ? R.drawable.fl_btn_primary : R.drawable.fl_btn_glass);
        tabPack.setBackgroundResource(type.equals("resourcepack") ? R.drawable.fl_btn_primary : R.drawable.fl_btn_glass);
        tabShader.setBackgroundResource(type.equals("shader") ? R.drawable.fl_btn_primary : R.drawable.fl_btn_glass);
    }

    private void runSearch() {
        final int my = ++seq;
        final String q = search.getText().toString().trim();
        final String t = type, gv = gameVersion, ld = loader;
        status.setText(R.string.flame_searching);
        io.execute(() -> {
            try {
                final List<ModrinthClient.Hit> r = ModrinthClient.search(q, t, gv, ld, 0);
                ui.post(() -> {
                    if (!isAdded() || my != seq) return;
                    hits.clear();
                    hits.addAll(r);
                    adapter.notifyDataSetChanged();
                    status.setText(r.isEmpty() ? getString(R.string.flame_no_results) : "");
                });
            } catch (Exception e) {
                ui.post(() -> {
                    if (isAdded() && my == seq) status.setText(R.string.flame_search_failed);
                });
            }
        });
    }

    private boolean canInstall(String t) {
        if (gameDir == null) { toast(getString(R.string.flame_no_instance_sel)); return false; }
        if (t.equals("mod") && loader.isEmpty()) { toast(getString(R.string.flame_need_loader)); return false; }
        return true;
    }

    private void install(ModrinthClient.Hit h) {
        if (!canInstall(type)) return;
        final String t = type, gv = gameVersion, ld = loader;
        final File dir = gameDir;
        if (busy.contains(h.id)) return;
        busy.add(h.id);
        adapter.notifyDataSetChanged();
        toast(getString(R.string.flame_installing, h.title));
        io.execute(() -> {
            try {
                String name = ModrinthClient.install(dir, h.id, t, gv, ld, 0);
                ui.post(() -> { busy.remove(h.id); done.add(h.id); if (isAdded()) adapter.notifyDataSetChanged(); toast(getString(R.string.flame_installed, name)); });
            } catch (Exception e) {
                ui.post(() -> { busy.remove(h.id); if (isAdded()) adapter.notifyDataSetChanged(); toast(getString(R.string.flame_install_failed, String.valueOf(e.getMessage()))); });
            }
        });
    }

    private void boost() {
        if (gameDir == null) { toast(getString(R.string.flame_no_instance_sel)); return; }
        if (!loader.equals("fabric") && !loader.equals("quilt")) { toast(getString(R.string.flame_boost_only_fabric)); return; }
        final String gv = gameVersion, ld = loader;
        final File dir = gameDir;
        toast(getString(R.string.flame_installing, "FPS mods"));
        io.execute(() -> {
            int ok = 0;
            for (String slug : BOOST) {
                try { ModrinthClient.install(dir, slug, "mod", gv, ld, 0); ok++; } catch (Exception ignored) { }
            }
            final int done = ok;
            ui.post(() -> toast(getString(R.string.flame_boost_done, done)));
        });
    }

    private void toast(String s) {
        if (isAdded()) Toast.makeText(requireContext(), s, Toast.LENGTH_SHORT).show();
    }

    private void loadIcon(final String url, final ImageView iv) {
        Bitmap b = ICONS.get(url);
        if (b != null) { iv.setImageBitmap(b); return; }
        io.execute(() -> {
            try {
                byte[] data = ModrinthClient.getBytes(url);
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = 2;
                final Bitmap bm = BitmapFactory.decodeByteArray(data, 0, data.length, o);
                if (bm == null) return;
                ICONS.put(url, bm);
                ui.post(() -> { if (url.equals(iv.getTag())) iv.setImageBitmap(bm); });
            } catch (Exception ignored) { }
        });
    }

    private static String compact(long n) {
        if (n >= 1_000_000) return String.format(Locale.US, "%.1fM", n / 1_000_000f);
        if (n >= 1_000) return String.format(Locale.US, "%.1fK", n / 1_000f);
        return String.valueOf(n);
    }

    @Override
    public void onDestroyView() {
        seq++;
        super.onDestroyView();
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return hits.size(); }
        @Override public Object getItem(int i) { return hits.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int i, View convert, ViewGroup parent) {
            if (convert == null)
                convert = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_mod, parent, false);
            final ModrinthClient.Hit h = hits.get(i);
            ((TextView) convert.findViewById(R.id.mod_title)).setText(h.title);
            ((TextView) convert.findViewById(R.id.mod_desc)).setText(h.desc);
            ((TextView) convert.findViewById(R.id.mod_meta)).setText(h.author + "  |  " + compact(h.downloads) + " downloads");
            ImageView icon = convert.findViewById(R.id.mod_icon);
            icon.setImageDrawable(null);
            icon.setTag(h.icon);
            if (h.icon != null && !h.icon.isEmpty()) loadIcon(h.icon, icon);
            Button ib = convert.findViewById(R.id.mod_install);
            boolean isBusy = busy.contains(h.id), isDone = done.contains(h.id);
            ib.setText(isBusy ? R.string.flame_installing_short : (isDone ? R.string.flame_installed_short : R.string.flame_install));
            ib.setEnabled(!isBusy);
            ib.setBackgroundResource(isDone ? R.drawable.fl_btn_glass : R.drawable.fl_btn_primary);
            ib.setOnClickListener(v -> install(h));
            return convert;
        }
    }
}
