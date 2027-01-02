package com.fastaccess.data.dao;

import android.os.Parcel;
import android.os.Parcelable;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The discussion of an event.
 */
@Getter @Setter @NoArgsConstructor
public class DiscussionModel implements Parcelable {

    private int number;
    private String title;
    private String htmlUrl;

    @Override public int describeContents() { return 0; }

    @Override public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(this.number);
        dest.writeString(this.title);
        dest.writeString(this.htmlUrl);
    }

    protected DiscussionModel(Parcel in) {
        this.number = in.readInt();
        this.title = in.readString();
        this.htmlUrl = in.readString();
    }

    public static final Creator<DiscussionModel> CREATOR = new Creator<DiscussionModel>() {
        @Override public DiscussionModel createFromParcel(Parcel source) {return new DiscussionModel(source);}

        @Override public DiscussionModel[] newArray(int size) {return new DiscussionModel[size];}
    };
}
