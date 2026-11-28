package git.artdeell.mojo.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.flame.FlameChatClient;
import git.artdeell.mojo.flame.FlameSocial;

import java.util.ArrayList;
import java.util.List;

public class FriendsFragment extends Fragment implements FlameChatClient.Listener {
    public static final String TAG = "FriendsFragment";

    private final List<String> mFriends = new ArrayList<>();
    private Adapter mAdapter;
    private TextView mStatus, mEmpty;
    private EditText mInput;

    public FriendsFragment() {
        super(R.layout.fragment_friends);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        mStatus = view.findViewById(R.id.friends_status);
        mEmpty = view.findViewById(R.id.friends_empty);
        mInput = view.findViewById(R.id.friend_input);
        ListView list = view.findViewById(R.id.friends_list);
        mAdapter = new Adapter();
        list.setAdapter(mAdapter);

        list.setOnItemClickListener((p, v, pos, id) -> {
            Bundle b = new Bundle();
            b.putString(ChatFragment.ARG_TO, mFriends.get(pos));
            Tools.swapFragment(requireActivity(), ChatFragment.class, ChatFragment.TAG, b);
        });
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            final String name = mFriends.get(pos);
            new AlertDialog.Builder(requireContext())
                    .setMessage(getString(R.string.flame_remove_friend, name))
                    .setPositiveButton(R.string.flame_remove, (d, w) -> {
                        FlameSocial.removeFriend(requireContext(), name);
                        reload();
                    })
                    .setNegativeButton(R.string.flame_cancel, null)
                    .show();
            return true;
        });

        Button add = view.findViewById(R.id.friend_add);
        add.setOnClickListener(v -> addFriend());
        mInput.setOnEditorActionListener((tv, action, ev) -> {
            if (action == EditorInfo.IME_ACTION_DONE) { addFriend(); return true; }
            return false;
        });
        view.findViewById(R.id.friends_global).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), ChatFragment.class, ChatFragment.TAG, null));
        reload();
    }

    private void addFriend() {
        String n = mInput.getText().toString().trim();
        if (!FlameSocial.validName(n)) {
            Toast.makeText(requireContext(), R.string.flame_bad_name, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!FlameSocial.addFriend(requireContext(), n)) {
            Toast.makeText(requireContext(), R.string.flame_friend_exists, Toast.LENGTH_SHORT).show();
            return;
        }
        mInput.setText("");
        reload();
    }

    private void reload() {
        mFriends.clear();
        mFriends.addAll(FlameSocial.getFriends(requireContext()));
        mEmpty.setVisibility(mFriends.isEmpty() ? View.VISIBLE : View.GONE);
        mAdapter.notifyDataSetChanged();
        updateStatus();
    }

    private void updateStatus() {
        if (!FlameSocial.isConfigured(requireContext())) {
            mStatus.setText(R.string.flame_not_setup);
            return;
        }
        switch (FlameChatClient.get().state()) {
            case FlameChatClient.ST_CONNECTED: mStatus.setText(R.string.flame_connected); break;
            case FlameChatClient.ST_ERROR: mStatus.setText(R.string.flame_disconnected); break;
            default: mStatus.setText(R.string.flame_connecting);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        FlameChatClient.get().attach(requireContext(), this);
    }

    @Override
    public void onStop() {
        FlameChatClient.get().detach(this);
        super.onStop();
    }

    @Override
    public void onUpdate() {
        if (!isAdded()) return;
        mAdapter.notifyDataSetChanged();
        updateStatus();
    }

    private boolean isOnline(String name) {
        for (String s : FlameChatClient.get().online()) if (s.equalsIgnoreCase(name)) return true;
        return false;
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return mFriends.size(); }
        @Override public Object getItem(int i) { return mFriends.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int i, View convert, ViewGroup parent) {
            if (convert == null)
                convert = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_friend, parent, false);
            String name = mFriends.get(i);
            boolean on = isOnline(name);
            ((TextView) convert.findViewById(R.id.friend_name)).setText(name);
            ((TextView) convert.findViewById(R.id.friend_state)).setText(on ? R.string.flame_online : R.string.flame_offline);
            convert.findViewById(R.id.friend_dot).setBackgroundResource(on ? R.drawable.fl_dot_on : R.drawable.fl_dot_off);
            return convert;
        }
    }
}
