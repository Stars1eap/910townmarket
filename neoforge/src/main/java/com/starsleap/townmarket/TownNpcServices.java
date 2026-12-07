package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class TownNpcServices {
    private TownNpcServices() {
    }

    static String title(String role) {
        return switch (role) {
            case "blacksmith" -> "铁匠";
            case "innkeeper" -> "酒馆老板娘";
            case "quartermaster" -> "仓库总管";
            case "priest" -> "司祭";
            case "captain" -> "卫兵队长";
            case "steward" -> "市政管家";
            case "baker" -> "面包师";
            case "gardener" -> "园丁";
            case "airship" -> "飞艇管理员";
            case "gatekeeper" -> "城门值守";
            case "clerk" -> "市政书记";
            case "guildmaster" -> "公会会长";
            case "fisher" -> "渔夫";
            default -> "特殊居民";
        };
    }

    static String optionLabel(String role) {
        return switch (role) {
            case "blacksmith" -> "整理随身装备";
            case "innkeeper" -> "在旅店休息";
            case "quartermaster" -> "清点仓库物资";
            case "priest" -> "接受静心祝福";
            case "captain" -> "询问城防情况";
            case "steward" -> "查看城镇概览";
            case "baker" -> "领取今日面包";
            case "gardener" -> "领取今日花束";
            case "airship" -> "询问北门航线";
            case "gatekeeper" -> "问问怎样走到集市";
            case "clerk" -> "查阅城镇手册";
            case "guildmaster" -> "了解公会和镇务板";
            case "fisher" -> "打听码头的潮汐";
            default -> "聊聊这座城";
        };
    }

    static String use(ServerPlayer player, String role) {
        String key = player.getUUID() + "|" + role;
        long day = player.level().getGameTime() / 24000L;
        Long used = TownMarketMod.teamStore().npcServiceDays.get(key);
        boolean repeatable = switch (role) {
            case "quartermaster", "captain", "steward", "airship", "gatekeeper", "clerk", "guildmaster", "fisher" -> true;
            default -> false;
        };
        if (!repeatable && used != null && used == day) {
            return "今天已经麻烦过这位居民了。明天再来，他还记得你的帮忙。";
        }

        String result = switch (role) {
            case "blacksmith" -> {
                ItemStack held = player.getMainHandItem();
                if (held.isEmpty() || !held.isDamageableItem() || held.getDamageValue() <= 0) {
                    yield "铁匠看了看你的手：“没有需要修的装备。下一次带点磨损来的旧刀来。”";
                }
                held.setDamageValue(Math.max(0, held.getDamageValue() - 120));
                yield "铁匠替你打磨了手中的装备，耐久恢复了一部分。";
            }
            case "innkeeper" -> {
                player.setHealth(player.getMaxHealth());
                player.getFoodData().setFoodLevel(20);
                yield "你在旅店后院歇了一会儿，生命和饱食度恢复了。";
            }
            case "quartermaster" -> "仓库总管翻了翻账册：“东仓收粮，西仓放料，城里的订单都记在 910 账本上。”";
            case "priest" -> {
                player.removeEffect(MobEffects.POISON);
                player.removeEffect(MobEffects.WEAKNESS);
                player.removeEffect(MobEffects.SLOWNESS);
                yield "司祭为你做了简短的祝福，身上的负面效果被清除了。";
            }
            case "captain" -> "卫兵队长指向城墙：“南北门、墙塔和主街都有 910 守备队。旗帜在哪里，巡逻线就到哪里。”";
            case "steward" -> {
                MarketState market = TownMarketMod.marketState(player);
                yield "市政管家报告：“当前团队为 " + market.name
                        + "，余额 " + String.format(java.util.Locale.ROOT, "%.2f", market.balance)
                        + "。中央交易厅负责市场，四区由独立责任人管理。”";
            }
            case "baker" -> {
                give(player, new ItemStack(Items.BREAD, 3));
                yield "面包师递来三块刚出炉的面包：“路上吃，别空着肚子赶集。”";
            }
            case "gardener" -> {
                give(player, new ItemStack(
                        player.level().getRandom().nextBoolean() ? Items.POPPY : Items.DANDELION,
                        3
                ));
                yield "园丁剪了一小束花给你：“南边水塘边的樱树刚开，替 910 城添点颜色。”";
            }
            case "airship" -> {
                BlockPos landing = player.blockPosition();
                for (String value : TownMarketMod.teamStore().marketStalls) {
                    String[] parts = value.split("\\|");
                    if (parts.length != 4) {
                        continue;
                    }
                    try {
                        landing = new BlockPos(
                                Integer.parseInt(parts[1]),
                                Integer.parseInt(parts[2]),
                                Integer.parseInt(parts[3]) - 276
                        );
                        break;
                    } catch (NumberFormatException ignored) {
                    }
                }
                yield "飞艇管理员指着北面：“主航线从北门外降落，集合点在 "
                        + landing.getX() + ", " + landing.getZ()
                        + "。飞行器只停在外围，不会穿过主城。”";
            }
            case "clerk" -> "市政书记展开一本蓝金封皮的册子：“市场、团队、任务和城规都能从 910 手册查询。”";
            case "guildmaster" -> "唐砚把新登记的差事贴上木板：“市民发的委托都归这块板。想做生意，往厅里走几步找阿九。”";
            case "fisher" -> "沈潮正把缆绳绕过木桩：“落潮前去看鱼篓。上船时别跨绳，水下的礁石比看起来近。”";
            case "gatekeeper" -> "伊森指了指主街：“往南走，绕过交易厅就是摊位。左边是铁匠铺，右边的旅店有热饭。”";
            default -> "居民和你聊了几句今天的集市和天气。";
        };
        if (!repeatable) {
            TownMarketMod.teamStore().npcServiceDays.put(key, day);
            TownMarketMod.saveTeamData();
        }
        return result;
    }

    static void message(ServerPlayer player, String role, String message) {
        player.sendSystemMessage(Component.literal(
                "[" + title(role) + "] " + message
        ).withStyle(ChatFormatting.AQUA));
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        player.getInventory().add(stack);
        if (!stack.isEmpty()) {
            player.drop(stack, false, Prediction.SERVER_ONLY);
        }
    }
}
