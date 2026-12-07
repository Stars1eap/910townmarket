package com.starsleap.townmarket;

import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

import static com.starsleap.townmarket.TownChapterRules.*;

/** Chapter scenes are tied to a speaker, not to generic dialogue that any resident can repeat. */
final class TownChapterDialogue {
    static final String TITLE = "街巷有回声";
    private static final int STORY_TOPIC = 12;

    private TownChapterDialogue() {}

    static String option(ServerPlayer player, String role) {
        if (!TownChapter.mayTalk(player, role)) return null;
        Beat beat = TownChapter.personal(player).beat();
        if (!beat.speaker.equals(role)) return "聊聊街巷现在的样子";
        if (beat.project() == null) return beat.goal;
        return switch (TownChapter.works(player.level(), beat.project()).phase()) {
            case OPEN -> "我备好了「" + beat.project().title + "」的材料";
            case FUNDED, BUILDING -> "问问「" + beat.project().title + "」的进度";
            case DONE -> "看看「" + beat.project().title + "」完工后的样子";
        };
    }

    static String description(ServerPlayer player, String role) {
        Beat beat = TownChapter.personal(player).beat();
        Project project = beat.project();
        return beat.speaker.equals(role) && project != null && TownChapter.works(player.level(), project).phase() == Phase.OPEN
                ? "交付：" + TownChapter.materials(project) : "第二章 · " + TITLE;
    }

    static List<String> talk(ServerPlayer player, String role, String personKey) {
        if (!TownChapter.mayTalk(player, role)) return List.of();
        var personal = TownChapter.personal(player);
        Beat beat = personal.beat();
        if (!beat.speaker.equals(role)) {
            String memory = memory(personal, role);
            return memory == null ? List.of() : List.of(memory);
        }
        Project project = beat.project();
        Phase phase = project == null ? Phase.OPEN : TownChapter.works(player.level(), project).phase();
        if (project != null && phase == Phase.OPEN) return TownChapter.donate(player, project);
        Beat next = beat.after(role, phase);
        if (next == beat) return List.of(switch (phase) {
            case FUNDED -> "材料已经收下。过今晚午夜，工具和工人就会到位。";
            case BUILDING -> "今天还在做最后一道工序。再过一个游戏内午夜可以来看看。";
            default -> throw new IllegalStateException("Unexpected story phase: " + phase);
        }, TownChapter.journalLine(player, project));
        if (!TownChapter.savePersonal(player, personal.withBeat(next))) return List.of("手册不能写入，等记录恢复后再来交谈。" );
        boolean bond = TownVisits.discuss(player, personKey, STORY_TOPIC);
        if (project != null) TownChapter.thank(player, project);
        List<String> lines = new ArrayList<>(scene(beat));
        if (bond) lines.add("街巷记忆 · 个人好感 +1");
        if (next != Beat.DONE) lines.add("下一站：" + TownStory.destination(player, next.speaker));
        else lines.add("第二章已归档。以后回访参与此事的居民，会聊起这两处变化。" );
        return lines;
    }

    private static List<String> scene(Beat beat) {
        return switch (beat) {
            case INN -> List.of("玛拉把冷掉的汤移到火边：‘给西市夜班的。热了两回，还没等到送餐的人。’",
                    "‘面包师比我熟这条路。她在袋子上画了一条线——你替我问问，线怎么忽然拐了两道弯？’");
            case BREAD -> List.of("面包师翻过包装纸，露出油印下面的地图：‘这道蓝的原是木桥。两岸都踏得实，偏偏中间的板松了。’",
                    "‘我能绕，就怕赶晚班的人摸黑试着跳。赫尔曼替方栎留着旧钉，你问他还能不能用。’");
            case FORGE -> List.of("赫尔曼把两根钉子往台上一磕，锈皮落了一地：‘这批不行。水没漫上路，钉脚还是吃了潮。’",
                    "‘方栎量过桥口。准备云杉木板和新铁锭，交给他；先验两边的脚，再验中间的板。’");
            case BRIDGE -> List.of("方栎把水平尺收起来：‘先让运面包的推车过。你走在后面听，一个响的钉头都没有。’",
                    "‘桥交给镇里了。跟队长说一声，他还在排绕道的班。’");
            case WATCH -> List.of("队长用指节压平夜巡图，把西市那段折线擦了：‘你给我省下一截路。我得把这截巡夜还给东市。’",
                    "‘东市的晚归道亮一头、暗一头。别拿高塔的灯对着窗口照，先问花园管事。’");
            case GARDEN -> List.of("花园管事把灯举到腰际，又往地面放低：‘照脚边，别照人家的枕头。花圃旁这三个位置就好。’",
                    "‘闻星认得我画的三片叶子。拿石砖和灯笼去，他知道该怎么立。’");
            case LAMPS -> List.of("闻星抬头看了一眼居民家的窗，又确认路面没有暗角：‘窗子里的人能睡，窗子外的人能回家。’",
                    "‘去告诉阿玖吧。桥和灯写在同一页，别漏了谁先提的。’");
            case RETURN -> List.of("阿玖把「巡夜绕行」那一页从夹缝里抽出来，换成两张验收单。",
                    "‘以前我们只记运进城多少箱货。这一页，就记汤少凉了一回、晚班的人能早点回家。’");
            case DONE -> throw new IllegalStateException();
        };
    }

    static String memory(Personal personal, String role) {
        int n = personal.beat().ordinal();
        if (n >= Beat.WATCH.ordinal()) {
            switch (role) {
                case "innkeeper": return "玛拉把盖子扣紧：‘昨天那锅端过去还是烫的。你哪天早来，我给你留第一勺。’";
                case "baker": return "面包师把旧的绕行纸折成垫盘：‘现在袋上只画一道直线。我腾出来的工夫，够多烤一炉。’";
                case "blacksmith": return "赫尔曼把新钉和旧钉分放两只木桶：‘下场雨我去验一遍。好东西得有人保养。’";
                case "bridgekeeper": return "方栎把水平尺夹进围裙：‘推车过桥的轮印越来越多。这回我不擦，留着量车辙。’";
                default: break;
            }
        }
        if (n >= Beat.RETURN.ordinal()) {
            return switch (role) {
                case "captain" -> "队长收起巡夜图：‘东市现在能看清自己鞋尖了。我把多出来的班排到城墙背风面。’";
                case "gardener" -> "花园管事指指半掩的窗：‘以前大家嫌暗，这几晚有人留着窗透气。灯摆得正好。’";
                case "lamplighter" -> "闻星在灯柱脚摸了一圈：‘灯还是那三盏。有人路过顺手把积叶扫了，亮堂是大家的事。’";
                case "vendor" -> n == Beat.DONE.ordinal() ? "阿玖拍了拍夹进账簿的验收单：‘这页留着。以后谁接手，都得知道街是怎么变亮的。’" : null;
                default -> null;
            };
        }
        return null;
    }
}
