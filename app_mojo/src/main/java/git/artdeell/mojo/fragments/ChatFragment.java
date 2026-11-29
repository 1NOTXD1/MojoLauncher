package git.artdeell.mojo.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import android.view.Gravity;

import git.artdeell.mojo.R;
import git.artdeell.mojo.flame.FlameChatClient;
import git.artdeell.mojo.flame.FlameSocial;

import java.util.ArrayList;
import java.util.List;

public class ChatFragment extends Fragment implements FlameChatClient.Listener {
    public static final String TAG = "ChatFragment";
    public static final String ARG_TO = "to";

    private final List<FlameChatClient.Msg> mShown = new ArrayList<>();
    private String mTo = "";
    private Adapter mAdapter;
    private TextView mStatus;
    private View mSetup, mList, mInputRow;
    private EditText mServerInput, mNameInput, mInput;

    public ChatFragment() {
        super(R.layout.fragment_chat);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Bundle args = getArguments();
        mTo = args != null ? args.getString(ARG_TO, "") : "";

        TextView title = view.findViewById(R.id.chat_title);
        title.setText(mTo.isEmpty() ? getString(R.string.flame_chat_server) : getString(R.string.flame_dm_with, mTo));
        mStatus = view.findViewById(R.id.chat_status);
        mSetup = view.findViewById(R.id.chat_setup);
        mList = view.findViewById(R.id.chat_list);
        mInputRow = view.findViewById(R.id.chat_input_row);
        mServerInput = view.findViewById(R.id.chat_server_input);
        mNameInput = view.findViewById(R.id.chat_name_input);
        mInput = view.findViewById(R.id.chat_input);

        mServerInput.setText(FlameSocial.getServer(requireContext()));
        mNameInput.setText(FlameSocial.getUser(requireContext()));

        mAdapter = new Adapter();
        ((ListView) mList).setAdapter(mAdapter);

        view.findViewById(R.id.chat_server).setOnClickListener(v -> showSetup(mSetup.getVisibility() != View.VISIBLE));
        view.findViewById(R.id.chat_connect).setOnClickListener(v -> connect());
        view.findViewById(R.id.chat_send).setOnClickListener(v -> sendMessage());
        mInput.setOnEditorActionListener((tv, action, ev) -> {
            if (action == EditorInfo.IME_ACTION_SEND) { sendMessage(); return true; }
            return false;
        });

        if (mTo.isEmpty()) view.findViewById(R.id.chat_server).setVisibility(View.GONE);
        showSetup(mTo.isEmpty() || !FlameSocial.isConfigured(requireContext()));
    }

    private void showSetup(boolean show) {
        mSetup.setVisibility(show ? View.VISIBLE : View.GONE);
        mList.setVisibility(show ? View.GONE : View.VISIBLE);
        mInputRow.setVisibility(show ? View.GONE : View.VISIBLE);
        updateStatus();
    }

    private void connect() {
        String server = mServerInput.getText().toString().trim();
        String name = mNameInput.getText().toString().trim();
        if (server.isEmpty()) {
            Toast.makeText(requireContext(), R.string.flame_need_server, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!FlameSocial.validName(name)) {
            Toast.makeText(requireContext(), R.string.flame_bad_name, Toast.LENGTH_SHORT).show();
            return;
        }
        FlameSocial.setServer(requireContext(), server);
        FlameSocial.setUser(requireContext(), name);
        FlameChatClient.get().restart(requireContext());
        if (mTo.isEmpty()) {
            getParentFragmentManager().popBackStack();
            return;
        }
        showSetup(false);
        rebuild();
    }

    private void sendMessage() {
        String t = mInput.getText().toString().trim();
        if (t.isEmpty() || !FlameSocial.isConfigured(requireContext())) return;
        FlameChatClient.get().send(requireContext(), mTo, t);
        mInput.setText("");
    }

    @Override
    public void onStart() {
        super.onStart();
        FlameChatClient.get().attach(requireContext(), this);
        rebuild();
    }

    @Override
    public void onStop() {
        FlameChatClient.get().detach(this);
        super.onStop();
    }

    @Override
    public void onUpdate() {
        if (!isAdded()) return;
        rebuild();
    }

    private void updateStatus() {
        if (mStatus == null) return;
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

    private void rebuild() {
        String me = FlameSocial.getUser(requireContext());
        mShown.clear();
        if (mTo.isEmpty()) { updateStatus(); return; }
        for (FlameChatClient.Msg m : FlameChatClient.get().history()) {
            if ((m.from.equalsIgnoreCase(me) && m.to.equalsIgnoreCase(mTo))
                    || (m.from.equalsIgnoreCase(mTo) && m.to.equalsIgnoreCase(me))) {
                mShown.add(m);
            }
        }
        mAdapter.notifyDataSetChanged();
        updateStatus();
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return mShown.size(); }
        @Override public Object getItem(int i) { return mShown.get(i); }
        @Override public long getItemId(int i) { return mShown.get(i).id; }

        @Override
        public View getView(int i, View convert, ViewGroup parent) {
            if (convert == null)
                convert = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat_msg, parent, false);
            FlameChatClient.Msg m = mShown.get(i);
            boolean mine = m.from.equalsIgnoreCase(FlameSocial.getUser(parent.getContext()));
            LinearLayout bubble = convert.findViewById(R.id.msg_bubble);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) bubble.getLayoutParams();
            lp.gravity = mine ? Gravity.END : Gravity.START;
            bubble.setLayoutParams(lp);
            bubble.setBackgroundResource(mine ? R.drawable.fl_bubble_me : R.drawable.fl_bubble_other);
            TextView name = convert.findViewById(R.id.msg_name);
            name.setText(m.from);
            name.setVisibility(mine ? View.GONE : View.VISIBLE);
            ((TextView) convert.findViewById(R.id.msg_text)).setText(m.text);
            return convert;
        }
    }
}
