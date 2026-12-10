package wtf.beatrice.hubthat;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

public final class BukkitTestSupport {
    private BukkitTestSupport() {}

    public static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                switch (method.getName()) {
                    case "equals": return self == args[0];
                    case "hashCode": return System.identityHashCode(self);
                    case "toString": return type.getSimpleName() + " test double";
                    default: throw new AssertionError(method);
                }
            }
            return handler.invoke(self, method, args);
        }));
    }

    public static Command command(String name) {
        return new Command(name) {
            @Override
            public boolean execute(CommandSender sender, String label, String[] args) {
                throw new AssertionError("Call the executor under test directly");
            }
        };
    }
}
