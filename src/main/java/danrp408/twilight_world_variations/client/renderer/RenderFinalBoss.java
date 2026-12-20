package danrp408.twilight_world_variations.client.renderer;

import twilightforest.client.model.ModelTFKobold;
import twilightforest.client.renderer.entity.RenderTFKobold;

/**
 * G2: renders the placeholder Final Boss with the Twilight Forest kobold model and texture
 * (registered in TwilightWorldVariations.init on the client side only).
 */
public class RenderFinalBoss extends RenderTFKobold {
    public RenderFinalBoss() {
        super(new ModelTFKobold(), 0.625F, "kobold.png");
    }
}
