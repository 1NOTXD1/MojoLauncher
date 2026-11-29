package com.kdt.mcgui;

import android.content.*;
import android.content.res.TypedArray;
import android.graphics.*;
import android.util.*;

import androidx.core.content.res.ResourcesCompat;

import git.artdeell.mojo.R;

public class MineButton extends androidx.appcompat.widget.AppCompatButton {

	private boolean mKeepXmlBackground;

	public MineButton(Context ctx) {
		this(ctx, null);
	}

	public MineButton(Context ctx, AttributeSet attrs) {
		super(ctx, attrs);
		if (attrs != null) {
			TypedArray a = ctx.obtainStyledAttributes(attrs, new int[]{android.R.attr.background});
			mKeepXmlBackground = a.hasValue(0);
			a.recycle();
		}
		init();
	}

	public void init() {
		setTypeface(ResourcesCompat.getFont(getContext(), R.font.poppins_bold));
		if (!mKeepXmlBackground) {
			setBackground(ResourcesCompat.getDrawable(getResources(), R.drawable.mine_button_background, null));
		}
		setTextColor(0xFFFFFFFF);
		setStateListAnimator(null);
		setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimensionPixelSize(R.dimen._13ssp));
	}

}
