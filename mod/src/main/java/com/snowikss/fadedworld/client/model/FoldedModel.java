package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.FoldedMesh;
import com.snowikss.fadedworld.entity.FoldedEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/** Far too long, and most of the time folded up. Three poses: a heap on the ground, on all fours, standing over somebody. */
public class FoldedModel extends HierarchicalModel<FoldedEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("folded"), "main");
    /** Every bone turns only forward and back, so a pose is a list of slopes against the ground, in degrees (see BONES), then hip height and how far knees and elbows stand out. */
    private static final float[] HEAP = {-152, 4, 0, 26, 66, 116, 168, 196, 214, 74, -84, -92, 22.5F, 20, 16};
    private static final float[] CRAWL = {-96, 34, 4, 62, 84, 98, 66, 34, 4, -44, 16, -70, 9.5F, 26, 30};
    private static final float[] STAND = {-13, 11, 0, 4, 20, 40, 68, 96, 40, -8, -26, -12, 1, 3, 7};
    private final ModelPart root, hips, spine, waist, chest, neck, nape, head;
    private final ModelPart[] leg = new ModelPart[2], shin = new ModelPart[2], foot = new ModelPart[2], arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2];
    private final ModelPart[][] near = new ModelPart[2][4], far = new ModelPart[2][4];
    /** Hair and loose skin: they hang straight down whatever the bone they grow on does. */
    private final ModelPart[] loose = new ModelPart[18], tips = new ModelPart[18];
    private final float[] pose = new float[HEAP.length];
    private float heap, stand;

    public FoldedModel(ModelPart root) {
        this.root = root;
        hips = root.getChild("hips");
        spine = hips.getChild("spine");
        waist = spine.getChild("waist");
        chest = waist.getChild("chest");
        neck = chest.getChild("neck");
        nape = neck.getChild("nape");
        head = nape.getChild("head");
        for (int i = 0; i < 6; i++) {
            loose[i] = head.getChild("hair" + i).getChild("hair" + i + "_a");
            tips[i] = loose[i].getChild("hair" + i + "_tip");
            loose[6 + i] = (i % 2 == 1 ? chest : waist).getChild("peel" + i + "_a");
            tips[6 + i] = loose[6 + i].getChild("peel" + i + "_tip");
        }
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "_r" : "_l";
            leg[i] = hips.getChild("leg" + s);
            shin[i] = leg[i].getChild("shin" + s);
            foot[i] = shin[i].getChild("foot" + s);
            arm[i] = chest.getChild("arm" + s);
            fore[i] = arm[i].getChild("fore" + s);
            hand[i] = fore[i].getChild("hand" + s);
            for (int j = 0; j < 3; j++) {
                String n = "arm" + s + j;
                loose[12 + i * 3 + j] = (j == 2 ? fore[i] : arm[i]).getChild(n + "_a");
                tips[12 + i * 3 + j] = loose[12 + i * 3 + j].getChild(n + "_tip");
            }
            for (int j = 0; j < 4; j++) {
                near[i][j] = hand[i].getChild("finger" + s + j);
                far[i][j] = near[i][j].getChild("finger" + s + j + "b");
            }
        }
    }

    public static LayerDefinition createBodyLayer() {
        return FoldedMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(FoldedEntity e, float limbSwing, float limbAmount, float partial) {
        heap = e.heapAmount(partial);
        stand = e.standAmount(partial);
    }

    @Override
    public void setupAnim(FoldedEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        for (int i = 0; i < pose.length; i++) pose[i] = Mth.lerp(stand, Mth.lerp(heap, CRAWL[i], HEAP[i]), STAND[i]);
        float t = age + e.getId() * 17, alive = 1 - heap, crawl = alive * (1 - stand);
        float walk = Math.min(1, limbAmount * 1.5F) * crawl;
        // The heap does not breathe while it is a heap; standing, it leans in little by little.
        float lean = Mth.sin(t * 0.045F) * 3 * stand;
        hips.y += pose[12] + Mth.sin(limbSwing * 1.3F) * walk * 0.8F;

        float hip = 0;
        turn(spine, pose[3] + lean * 0.3F, hip);
        turn(waist, pose[4] + lean * 0.6F, pose[3] + lean * 0.3F);
        turn(chest, pose[5] + lean, pose[4] + lean * 0.6F);
        turn(neck, pose[6] + lean, pose[5] + lean);
        turn(nape, pose[7] + lean * 0.5F, pose[6] + lean);
        turn(head, pose[8] + pitch * 0.4F * alive, pose[7] + lean * 0.5F);
        head.zRot += (0.20F + Mth.sin(t * 0.03F) * 0.12F) * stand;
        spine.zRot += Mth.cos(limbSwing * 0.65F) * walk * 0.12F;
        chest.zRot -= Mth.cos(limbSwing * 0.65F) * walk * 0.16F;
        neck.zRot += Mth.sin(limbSwing * 0.65F) * walk * 0.18F;

        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1;
            float a = Mth.sin(limbSwing * 0.65F) * s * walk, up = Math.max(0, Mth.cos(limbSwing * 0.65F) * s) * walk;
            turn(leg[i], pose[0] - a * 26 - up * 12, hip);
            turn(shin[i], pose[1] - a * 14 + up * 26, pose[0] - a * 26 - up * 12);
            turn(foot[i], pose[2], pose[1] - a * 14 + up * 26);
            leg[i].zRot += s * pose[13] * Mth.DEG_TO_RAD;
            float b = -a, lift = Math.max(0, -Mth.cos(limbSwing * 0.65F) * s) * walk;
            float sway = Mth.sin(t * 0.05F + i * 2) * 2 * stand;
            turn(arm[i], pose[9] - b * 24 - lift * 20 + sway, pose[5] + lean);
            turn(fore[i], pose[10] - b * 18 - lift * 8 + sway, pose[9] - b * 24 - lift * 20 + sway);
            turn(hand[i], pose[11], pose[10] - b * 18 - lift * 8 + sway);
            arm[i].zRot += s * pose[14] * Mth.DEG_TO_RAD;
            for (int j = 0; j < 4; j++) {
                float w = Mth.sin(t * 0.08F + j * 0.9F + i) * 0.10F * stand;
                near[i][j].xRot += 0.45F * heap - w;
                far[i][j].xRot += 0.5F * heap - w * 1.4F;
            }
            for (int j = 0; j < 3; j++) hang(12 + i * 3 + j, j == 2 ? pose[10] : pose[9], t);
        }
        for (int i = 0; i < 6; i++) {
            // the hair at the back falls straight; at the sides it lies along the face
            hang(i, i == 0 || i == 5 ? 0 : -pose[8], t);
            hang(6 + i, i % 2 == 1 ? pose[5] : pose[4], t);
        }
    }

    private void hang(int i, float slope, float t) {
        float w = Mth.sin(t * 0.04F + i * 1.7F) * 0.07F * (1 - heap);
        float down = Mth.clamp(-slope, -95, 95) * Mth.DEG_TO_RAD;
        loose[i].xRot = down * 0.8F + w;
        tips[i].xRot = down * 0.2F + w * 1.5F;
    }

    /** Gives the part its slope against the ground; `parent` is the slope of what it hangs on. */
    private static void turn(ModelPart p, float slope, float parent) {
        p.xRot = (slope - parent) * Mth.DEG_TO_RAD;
    }
}
