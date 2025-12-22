package ru.open.cu.student.memory.replacer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import ru.open.cu.student.memory.model.BufferSlot;

public class ClockReplacer implements Replacer {

    private final List<BufferSlot> slots = new ArrayList<>();
    private int hand = 0;

    @Override
    public synchronized void push(BufferSlot bufferSlot) {
        if (!slots.contains(bufferSlot)) {
            slots.add(bufferSlot);
        }
    }

    @Override
    public synchronized void delete(int pageId) {
        Iterator<BufferSlot> it = slots.iterator();
        while (it.hasNext()) {
            BufferSlot slot = it.next();
            if (slot.getPageId() == pageId) {
                it.remove();
                break;
            }
        }
        if (hand >= slots.size()) {
            hand = 0;
        }
    }

    @Override
    public synchronized BufferSlot pickVictim() {
        if (slots.isEmpty()) return null;

        while (true) {
            BufferSlot slot = slots.get(hand);

            if (slot.getUsageCount() == 0) {
                BufferSlot victim = slot;
                slots.remove(hand);
                if (hand >= slots.size()) {
                    hand = 0;
                }
                return victim;
            } else {
                slot.decrementUsage();
                hand = (hand + 1) % slots.size();
            }
        }
    }
}
