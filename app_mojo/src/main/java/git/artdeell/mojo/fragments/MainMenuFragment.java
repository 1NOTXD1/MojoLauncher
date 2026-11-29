package git.artdeell.mojo.fragments;

import static git.artdeell.mojo.Tools.openPath;
import static git.artdeell.mojo.Tools.shareLog;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.ProgressLayout;
import com.kdt.mcgui.mcVersionSpinner;

import git.artdeell.mojo.CustomControlsActivity;
import git.artdeell.mojo.R;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.contracts.OpenDocumentWithExtension;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;
import git.artdeell.mojo.flame.Skin3DView;
import git.artdeell.mojo.flame.SkinStore;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.utils.FileUtils;

import java.io.File;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";

    private mcVersionSpinner mVersionSpinner;
    private Skin3DView mSkinPreview;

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

        mDiscordButton.setOnClickListener(v -> Tools.openURL(requireActivity(), getString(R.string.social_media_invite)));
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation());
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        mPlayButton.setOnClickListener(v -> ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true));

        mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));

        mOpenDirectoryButton.setOnClickListener((v)-> openGameDirectory(v.getContext()));

        view.findViewById(R.id.nav_friends).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), FriendsFragment.class, FriendsFragment.TAG, null));
        view.findViewById(R.id.nav_mods).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), ModsFragment.class, ModsFragment.TAG, null));

        mPlayButton.setBackgroundResource(R.drawable.fl_btn_primary);
        final android.widget.TextView hero = view.findViewById(R.id.hero_title);
        hero.post(() -> {
            hero.getPaint().setShader(new android.graphics.LinearGradient(0, 0, 0, Math.max(hero.getHeight(), 1),
                    0xFFFFE9A8, 0xFFFF7A1F, android.graphics.Shader.TileMode.CLAMP));
            hero.invalidate();
        });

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

    private void refreshCharacter() {
        if (mSkinPreview == null) return;
        Context c = requireContext();
        mSkinPreview.setTextures(SkinStore.load(SkinStore.skinFile(c)), SkinStore.load(SkinStore.capeFile(c)));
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
    }

    private void runInstallerWithConfirmation() {
        if(!ProgressLayout.ensureNoOngoingTasks(requireContext())) return;
        mModInstallerLauncher.launch(null);
    }
}
