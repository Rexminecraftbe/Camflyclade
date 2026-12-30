package de.elia.cameraplugin.cost;

import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What a player lacks for {@code start-cost.money}, from the economy behind Vault. */
class VaultEconomyTest {

    /** What the plugin calls of Vault's economy. */
    public interface Economy {
        boolean has(OfflinePlayer player, double amount);

        Object withdrawPlayer(OfflinePlayer player, double amount);

        String format(double amount);
    }

    /** The same with the balance, which Vault has as well. */
    public interface WithBalance extends Economy {
        double getBalance(OfflinePlayer player);
    }

    private record Account(double balance) implements WithBalance {

        @Override
        public boolean has(OfflinePlayer player, double amount) {
            return balance >= amount;
        }

        @Override
        public Object withdrawPlayer(OfflinePlayer player, double amount) {
            return null;
        }

        @Override
        public String format(double amount) {
            return "$" + amount;
        }

        @Override
        public double getBalance(OfflinePlayer player) {
            if (balance < -1000.0) {
                throw new IllegalStateException("no account");
            }
            return balance;
        }
    }

    /** With 60 of 100 he is missing 40, as with the levels and the items - not 100. */
    @Test
    void lackingIsTheRestAndNotTheWholePrice() throws ReflectiveOperationException {
        assertEquals(40.0, new VaultEconomy(new Account(60.0), WithBalance.class).lacking(null, 100.0));
        assertEquals(105.0, new VaultEconomy(new Account(-5.0), WithBalance.class).lacking(null, 100.0));
    }

    /** Without a balance, or with one that would do and still does not count, it is the price. */
    @Test
    void lackingIsThePriceWhereTheBalanceSaysNothing() throws ReflectiveOperationException {
        assertEquals(100.0, new VaultEconomy(new Account(60.0), Economy.class).lacking(null, 100.0));
        assertEquals(100.0, new VaultEconomy(new Account(-9999.0), WithBalance.class).lacking(null, 100.0));
        assertEquals(100.0, new VaultEconomy(new Account(500.0), WithBalance.class).lacking(null, 100.0));
    }
}
