package org.schabi.newpipe.extractor.subscription;

import java.io.Serializable;
import java.util.Objects;

/** Java 8 form of the upstream record (minSdk 16 cannot use D8 record desugaring). */
public final class SubscriptionItem implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final SubscriptionItem INVALID =
            new SubscriptionItem(Integer.MIN_VALUE, "Invalid", "Invalid");

    private final int serviceId;
    private final String url;
    private final String name;

    public SubscriptionItem(final int serviceId, final String url, final String name) {
        this.serviceId = serviceId;
        this.url = url;
        this.name = name;
    }

    public int serviceId() {
        return serviceId;
    }

    public String url() {
        return url;
    }

    public String name() {
        return name;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof SubscriptionItem)) return false;
        final SubscriptionItem other = (SubscriptionItem) o;
        return serviceId == other.serviceId && Objects.equals(url, other.url) && Objects.equals(name, other.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(serviceId, url, name);
    }

    @Override
    public String toString() {
        return "SubscriptionItem[serviceId=" + serviceId + ", url=" + url + ", name=" + name + "]";
    }
}
