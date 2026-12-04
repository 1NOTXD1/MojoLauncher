package git.artdeell.mojo.fragments;

import static git.artdeell.mojo.Tools.openPath;
import static git.artdeell.mojo.Tools.shareLog;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;

import com.kdt.mcgui.AccountSpinner;
import com.kdt.mcgui.ProgressLayout;
import com.kdt.mcgui.mcVersionSpinner;

import git.artdeell.mojo.CustomControlsActivity;
import git.artdeell.mojo.R;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.contracts.OpenDocumentWithExtension;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;
import git.artdeell.mojo.authenticator.accounts.Account;
import git.artdeell.mojo.flame.AccountSkins;
import git.artdeell.mojo.flame.FlameLaunchOverlay;
import git.artdeell.mojo.flame.PressAnim;
import git.artdeell.mojo.flame.SkinHeadView;
import git.artdeell.mojo.flame.SkinSync;
import git.artdeell.mojo.flame.Skin3DView;
import git.artdeell.mojo.flame.SkinStore;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.prefs.LauncherPreferences;
import git.artdeell.mojo.utils.FileUtils;

import java.io.File;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";
    private static final int[] PERF_VALUES = {50, 75, 100};

    private mcVersionSpinner mVersionSpinner;
    private Skin3DView mSkinPreview;
    private TextView mStats;
    private final Button[] mPerf = new Button[3];
    private View mShine;
    private Bitmap mCurrentSkin;
    private final Runnable mShineLoop = this::sweepShine;
    private SkinHeadView mHead;
    private TextView mChipName, mTip;
    private FlameLaunchOverlay mOverlay;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private String mAccountKey = "";
    private int mTipIndex;
    private boolean mResumed;
    private final Runnable mTick = new Runnable() {
        @Override public void run() {
            if (!mResumed || !isAdded()) return;
            pollAccount(false);
            mHandler.postDelayed(this, 1500);
        }
    };
    private final Runnable mTipTick = new Runnable() {
        @Override public void run() {
            if (!mResumed || !isAdded() || mTip == null) return;
            int[] tips = {R.string.flame_tip1, R.string.flame_tip2, R.string.flame_tip3, R.string.flame_tip4, R.string.flame_tip5};
            mTip.animate().alpha(0f).setDuration(220).withEndAction(() -> {
                if (!isAdded() || mTip == null) return;
                mTip.setText(tips[mTipIndex++ % tips.length]);
                mTip.animate().alpha(0.75f).setDuration(260).start();
            }).start();
            mHandler.postDelayed(this, 6000);
        }
    };

    private final ActivityResultLauncher<Object> mModInstallerLauncher =
            registerForActivityResult(new OpenDocumentWithExtension("jar"), (data)->{
                if(data != null) Tools.launchModInstaller(requireContext(), data);
            });

    private final ActivityResultLauncher<String> mSkinPicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> onImagePicked(uri, false));
    private final ActivityResultLauncher<String> mCapePicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> onImagePicked(uri, true));

    public MainMenuFragment(){
        super(R.layout.fragment_launcher);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        View mDiscordButton = view.findViewById(R.id.social_media_button);
        Button mCustomControlButton = view.findViewById(R.id.custom_control_button);
        Button mInstallJarButton = view.findViewById(R.id.install_jar_button);
        Button mShareLogsButton = view.findViewById(R.id.share_logs_button);
        Button mOpenDirectoryButton = view.findViewById(R.id.open_files_button);

        ImageButton mEditProfileButton = view.findViewById(R.id.edit_profile_button);
        Button mPlayButton = view.findViewById(R.id.play_button);
        mVersionSpinner = view.findViewById(R.id.mc_version_spinner);
        mStats = view.findViewById(R.id.hero_stats);
        mHead = view.findViewById(R.id.account_head);
        mChipName = view.findViewById(R.id.account_name);
        mTip = view.findViewById(R.id.hero_tip);
        mOverlay = view.findViewById(R.id.launch_overlay);

        mDiscordButton.setOnClickListener(v -> Tools.openURL(requireActivity(), getString(R.string.social_media_invite)));
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation());
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        mPlayButton.setOnClickListener(v -> startLaunch());

        mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));

        mOpenDirectoryButton.setOnClickListener((v)-> openGameDirectory(v.getContext()));

        view.findViewById(R.id.nav_mods).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), ModsFragment.class, ModsFragment.TAG, null));
        view.findViewById(R.id.nav_packs).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), SearchModFragment.class, SearchModFragment.TAG, null));

        mSkinPreview = view.findViewById(R.id.skin_preview);
        view.findViewById(R.id.skin_button).setOnClickListener(v -> mSkinPicker.launch("image/png"));
        view.findViewById(R.id.cape_button).setOnClickListener(v -> mCapePicker.launch("image/png"));
        view.findViewById(R.id.reset_skin_button).setOnClickListener(v -> {
            SkinStore.reset(requireContext());
            refreshCharacter();
        });
        refreshCharacter();

        mCustomControlButton.setOnLongClickListener((v)->{
            Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null);
            return true;
        });

        // performance presets (render resolution)
        mPerf[0] = view.findViewById(R.id.perf_saver);
        mPerf[1] = view.findViewById(R.id.perf_balanced);
        mPerf[2] = view.findViewById(R.id.perf_max);
        for (int i = 0; i < 3; i++) {
            final int value = PERF_VALUES[i];
            mPerf[i].setOnClickListener(v -> setPerformance(value));
        }
        highlightPerf();

        // heading gradient
        final TextView hero = view.findViewById(R.id.hero_title);
        hero.post(() -> {
            hero.getPaint().setShader(new LinearGradient(0, 0, 0, Math.max(hero.getHeight(), 1),
                    0xFFFFE9A8, 0xFFFF7A1F, Shader.TileMode.CLAMP));
            hero.invalidate();
        });

        playIntro(view);
        mShine = view.findViewById(R.id.play_shine);
        PressAnim.attach(mPlayButton, mEditProfileButton, mCustomControlButton, mInstallJarButton, mShareLogsButton,
                mOpenDirectoryButton, mDiscordButton, view.findViewById(R.id.nav_home), view.findViewById(R.id.nav_mods),
                view.findViewById(R.id.nav_packs), view.findViewById(R.id.skin_button), view.findViewById(R.id.cape_button),
                view.findViewById(R.id.reset_skin_button), mPerf[0], mPerf[1], mPerf[2]);
        view.post(this::sweepShine);
    }

    private void sweepShine() {
        if (mShine == null || !isAdded() || !mResumed) { if (mShine != null) mHandler.postDelayed(mShineLoop, 1200); return; }
        View parent = (View) mShine.getParent();
        float end = parent.getWidth();
        mShine.setTranslationX(-mShine.getWidth());
        mShine.animate().translationX(end).setDuration(1100).withEndAction(() -> mHandler.postDelayed(mShineLoop, 2600)).start();
    }

    private void playIntro(View root) {
        float d = getResources().getDisplayMetrics().density;
        int[] ids = {R.id.hero_wordmark, R.id.hero_label, R.id.hero_title, R.id.hero_sub, R.id.hero_stats,
                R.id.hero_version_row, R.id.play_button, R.id.hero_perf, R.id.hero_tiles};
        for (int i = 0; i < ids.length; i++) {
            View v = root.findViewById(ids[i]);
            if (v == null) continue;
            v.setAlpha(0f);
            v.setTranslationX(-24f * d);
            v.animate().alpha(1f).translationX(0f).setStartDelay(55L * i).setDuration(360)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
        View card = root.findViewById(R.id.character_panel);
        card.setAlpha(0f);
        card.setTranslationX(48f * d);
        card.animate().alpha(1f).translationX(0f).setStartDelay(200).setDuration(450)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    private void setPerformance(int percent) {
        PreferenceManager.getDefaultSharedPreferences(requireContext()).edit().putInt("resolutionRatio", percent).apply();
        LauncherPreferences.PREF_SCALE_FACTOR = percent / 100f;
        highlightPerf();
        Toast.makeText(requireContext(), getString(R.string.flame_perf_set, percent), Toast.LENGTH_SHORT).show();
    }

    private void highlightPerf() {
        int cur = PreferenceManager.getDefaultSharedPreferences(requireContext())
                .getInt("resolutionRatio", Math.round(LauncherPreferences.PREF_SCALE_FACTOR * 100f));
        int best = 0, bestDiff = Integer.MAX_VALUE;
        for (int i = 0; i < 3; i++) {
            int diff = Math.abs(PERF_VALUES[i] - cur);
            if (diff < bestDiff) { bestDiff = diff; best = i; }
        }
        for (int i = 0; i < 3; i++)
            mPerf[i].setBackgroundResource(i == best ? R.drawable.fl_btn_primary : R.drawable.fl_btn_glass);
    }

    private static int countIn(File dir, boolean jarOnly) {
        String[] names = dir.list();
        if (names == null) return 0;
        int n = 0;
        for (String s : names) {
            if (s.endsWith(".part")) continue;
            if (!jarOnly || s.endsWith(".jar")) n++;
        }
        return n;
    }

    private void refreshStats() {
        if (mStats == null) return;
        int mods = 0, packs = 0, shaders = 0;
        Instance inst = Instances.loadSelectedInstance();
        if (inst != null) {
            File gd = inst.getGameDirectory();
            if (gd != null) {
                mods = countIn(new File(gd, "mods"), true);
                packs = countIn(new File(gd, "resourcepacks"), false);
                shaders = countIn(new File(gd, "shaderpacks"), false);
            }
        }
        mStats.setText(getString(R.string.flame_stats, mods, packs, shaders));
    }

    private void onImagePicked(Uri uri, boolean cape) {
        if (uri == null) return;
        boolean ok = SkinStore.save(requireContext(), uri, cape);
        Toast.makeText(requireContext(),
                ok ? (cape ? R.string.flame_cape_saved : R.string.flame_skin_saved)
                   : (cape ? R.string.flame_cape_invalid : R.string.flame_skin_invalid),
                Toast.LENGTH_SHORT).show();
        if (ok) refreshCharacter();
    }

    private Account currentAccount() {
        View sp = requireActivity().findViewById(R.id.account_spinner);
        if (sp instanceof AccountSpinner) {
            Object o = ((AccountSpinner) sp).getSelectedItem();
            if (o instanceof Account) return (Account) o;
        }
        return null;
    }

    private void refreshCharacter() {
        if (mSkinPreview == null || !isAdded()) return;
        Context c = requireContext();
        Bitmap skin = SkinStore.load(SkinStore.skinFile(c));
        Bitmap cape = SkinStore.load(SkinStore.capeFile(c));
        Account a = currentAccount();
        if (a != null && a.isMicrosoft) {
            if (skin == null) skin = SkinStore.load(AccountSkins.skinFile(c, a.profileId));
            if (cape == null) cape = SkinStore.load(AccountSkins.capeFile(c, a.profileId));
        }
        mCurrentSkin = skin != null ? skin : Skin3DView.getDefaultSkin(c);
        mSkinPreview.setTextures(skin, cape);
        if (mHead != null) mHead.setSkin(skin != null ? skin : Skin3DView.getDefaultSkin(c));
        if (mChipName != null) mChipName.setText(a != null ? a.username : getString(R.string.flame_add_account));
    }

    /** Called every ~1.5s while visible: keeps the chip + 3D player in sync with the selected account. */
    private void pollAccount(boolean force) {
        Account a = currentAccount();
        String key = a == null ? "none" : a.profileId + "|" + a.username;
        if (force || !key.equals(mAccountKey)) {
            mAccountKey = key;
            refreshCharacter();
            if (a != null && a.isMicrosoft) AccountSkins.refresh(requireContext(), a.profileId, this::refreshCharacter);
        }
    }

    private void startLaunch() {
        Instance inst = Instances.loadSelectedInstance();
        if (inst == null) { ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true); return; }
        Account a = currentAccount();
        mOverlay.setPlayer(mCurrentSkin, a != null ? a.username : "");
        mOverlay.start(inst.name == null || inst.name.isEmpty() ? "Minecraft" : inst.name);
        SkinSync.prepare(requireActivity(), inst, a != null ? a.username : "", a != null && a.isMicrosoft,
                () -> { if (isAdded()) ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true); });
    }

    private void openGameDirectory(Context context) {
        Instance instance = Instances.loadSelectedInstance();
        if(instance == null) {
            Toast.makeText(context, R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }
        File gameDirectory = instance.getGameDirectory();
        if(FileUtils.ensureDirectorySilently(gameDirectory)) {
            openPath(context, gameDirectory, false);
        }else {
            Toast.makeText(context, R.string.gamedir_open_failed, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        ExtraCore.setValue(ExtraConstants.REFRESH_ACCOUNT_SPINNER, true);
        refreshStats();
        mResumed = true;
        if (mOverlay != null && mOverlay.isShowing()) mOverlay.stop();
        pollAccount(true);
        mHandler.removeCallbacks(mTick);
        mHandler.postDelayed(mTick, 1500);
        mHandler.removeCallbacks(mTipTick);
        mHandler.post(mTipTick);
        mHandler.removeCallbacks(mShineLoop);
        mHandler.postDelayed(mShineLoop, 600);
    }

    @Override
    public void onPause() {
        mResumed = false;
        mHandler.removeCallbacksAndMessages(null);
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        mHandler.removeCallbacks(mShineLoop);
        if (mShine != null) mShine.animate().cancel();
        super.onDestroyView();
    }

    private void runInstallerWithConfirmation() {
        if(!ProgressLayout.ensureNoOngoingTasks(requireContext())) return;
        mModInstallerLauncher.launch(null);
    }
}
