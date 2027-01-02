package dev.miacademia.outages;

import dev.miacademia.outages.util.Phones;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

/** People who asked not to receive messages. Writing to them has a fine. */
public final class OptOutList {

    private final Set<String> phones;

    public OptOutList(Collection<String> phones) {
        this.phones = phones.stream().map(Phones::normalize).collect(Collectors.toUnmodifiableSet());
    }

    public boolean contains(String phone) {
        return phones.contains(Phones.normalize(phone));
    }
}
