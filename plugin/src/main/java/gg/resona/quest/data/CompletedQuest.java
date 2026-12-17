package gg.resona.quest.data;

/** A turned-in quest: how often and when. */
public final class CompletedQuest {
    public int count;
    public long first;
    public long last;

    public CompletedQuest() {
    }

    public CompletedQuest(long now) {
        this.count = 1;
        this.first = now;
        this.last = now;
    }
}
