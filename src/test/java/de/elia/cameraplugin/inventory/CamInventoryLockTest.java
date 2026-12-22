package de.elia.cameraplugin.inventory;

import de.elia.cameraplugin.session.CameraPlayers;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.block.BlockDispenseArmorEvent;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link CamInventoryLock#onDispensedArmor}: a dispenser puts no armour on a
 * camera, nor on the body that stands in for it.
 */
class CamInventoryLockTest {

    private static final UUID CAMERA = new UUID(0L, 1L);
    private static final UUID BODY = new UUID(0L, 2L);
    private static final UUID HITBOX = new UUID(0L, 3L);
    private static final UUID SOMEBODY = new UUID(0L, 4L);

    private static boolean turnedAway(UUID target) {
        CameraPlayers players = new CameraPlayers();
        players.put(CAMERA, null);
        players.addBody(BODY, CAMERA);
        players.addHitbox(HITBOX, CAMERA);
        LivingEntity entity = (LivingEntity) Proxy.newProxyInstance(CamInventoryLockTest.class.getClassLoader(),
                new Class<?>[]{LivingEntity.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> target;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        BlockDispenseArmorEvent event = new BlockDispenseArmorEvent(null, null, entity);
        new CamInventoryLock(players).onDispensedArmor(event);
        return event.isCancelled();
    }

    @Test
    void dispenserPutsNothingOnTheCameraNorOnItsBody() {
        assertEquals(true, turnedAway(CAMERA));
        assertEquals(true, turnedAway(BODY));
        assertEquals(true, turnedAway(HITBOX));
    }

    @Test
    void anybodyElseIsDressedAsEver() {
        assertEquals(false, turnedAway(SOMEBODY));
    }
}
