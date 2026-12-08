# README 素材来源

- [镇印](brand/townmarket910-seal.png) 使用游戏内真实的 `textures/block/town_emblem_seal.png`，按邻近像素放大，保留原本蓝金配色和镇名字形。
- [物品卡](items/) 使用模组 `textures/item` 里的终端、镇务手册、镇印令牌与北门提灯材质。背景是文档展示框，不修改游戏内材质。
- [镇民肖像](residents/) 按实际 `npc_skins/profiles.json` 的岗位与变体选层，合成皮肤的正视像素裁片。它们是图鉴预览，不是 3D 渲染或截图。
- [市政街区与城门](../repairs/v0.0.5-r3.md)、[修桥、布灯和镇务界面](../repairs/v0.0.6.md) 是独立测试世界中的实机照片。没有用生成图代替游戏画面。

更新源材质后，在仓库根目录使用安装了 Pillow 的 Python 执行 `python tools/texture-src/render-readme-media.py`。只会重建此目录中的文档预览。实机画面单独保存；引用截图时请标明版本，不用历史画面证明当前的实现或回归结果。
