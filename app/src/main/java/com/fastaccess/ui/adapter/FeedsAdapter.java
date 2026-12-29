package com.fastaccess.ui.adapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import android.view.ViewGroup;

import com.fastaccess.data.dao.model.Event;
import com.fastaccess.ui.adapter.viewholder.FeedsViewHolder;
import com.fastaccess.ui.widgets.recyclerview.BaseRecyclerAdapter;
import com.fastaccess.ui.widgets.recyclerview.BaseViewHolder;

import java.util.ArrayList;
import java.util.List;

/**
 * Created by Kosh on 11 Nov 2016, 2:07 PM
 */

public class FeedsAdapter extends BaseRecyclerAdapter<Event, FeedsViewHolder, BaseViewHolder.OnItemClickListener<Event>> {

    /**
     * Tells which events are on screen, to only load the details of those.
     */
    public interface OnEventVisibilityListener {
        void onEventShown(@NonNull Event event);

        void onEventHidden(@NonNull Event event);
    }

    private boolean noImage;
    @Nullable private OnEventVisibilityListener visibilityListener;

    public FeedsAdapter(@NonNull ArrayList<Event> events) {
        this(events, false);
    }

    public FeedsAdapter(@NonNull ArrayList<Event> events, boolean noImage) {
        super(events);
        this.noImage = noImage;
    }

    @Override protected FeedsViewHolder viewHolder(ViewGroup parent, int viewType) {
        return new FeedsViewHolder(FeedsViewHolder.getView(parent, noImage), this);
    }

    @Override protected void onBindView(FeedsViewHolder holder, int position) {
        Event event = getItem(position);
        Event previousEvent = holder.getEvent();
        if (visibilityListener != null && previousEvent != null && previousEvent != event) visibilityListener.onEventHidden(previousEvent);
        holder.bind(event);
        if (visibilityListener != null) visibilityListener.onEventShown(event);
    }

    @Override public void onViewRecycled(@NonNull FeedsViewHolder holder) {
        super.onViewRecycled(holder);
        if (visibilityListener != null && holder.getEvent() != null) visibilityListener.onEventHidden(holder.getEvent());
    }

    public void setVisibilityListener(@Nullable OnEventVisibilityListener visibilityListener) {
        this.visibilityListener = visibilityListener;
    }

    /**
     * Replaces the events without moving the ones on screen.
     */
    public void updateItems(@NonNull List<Event> events) {
        List<Event> oldEvents = new ArrayList<>(getData());
        DiffUtil.DiffResult result = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override public int getOldListSize() {
                return oldEvents.size();
            }

            @Override public int getNewListSize() {
                return events.size();
            }

            @Override public boolean areItemsTheSame(int oldPosition, int newPosition) {
                return oldEvents.get(oldPosition).getId() == events.get(newPosition).getId();
            }

            @Override public boolean areContentsTheSame(int oldPosition, int newPosition) {
                return false; // the time and the details can differ
            }

            @Override public Object getChangePayload(int oldPosition, int newPosition) {
                return events.get(newPosition); // keeps the row from blinking
            }
        }, false);
        getData().clear();
        getData().addAll(events);
        result.dispatchUpdatesTo(this);
    }

    public void onEventChanged(@NonNull Event event) {
        List<Event> events = getData();
        for (int i = 0; i < events.size(); i++) {
            if (events.get(i) == event) {
                notifyItemChanged(i, event); // the payload keeps the row from blinking
                return;
            }
        }
    }
}
