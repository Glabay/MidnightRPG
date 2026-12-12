import dev.midnightcoder.engine.core.Engine;
import dev.midnightcoder.rpg.MidnightRPG;

void main() {
    // The game loads its data once the server has confirmed it, behind the loading screen.
    Engine.start(new MidnightRPG());
}