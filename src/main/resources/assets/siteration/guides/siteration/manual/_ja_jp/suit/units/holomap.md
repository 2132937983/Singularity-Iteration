---
navigation:
  title: "戦術3Dホロマップ"
  icon: siteration:module/item_module_holomap
  parent: suit/index.md
  position: 16
item_ids:
  - siteration:module/item_module_holomap_mk2
  - siteration:module/item_module_holomap
---

# 戦術3Dホロマップ

<ItemImage id="siteration:module/item_module_holomap" scale="3" />

## 機能

このユニットは着用者の周囲 25 x 14 x 25 ブロックを箱型の3Dホログラムで表示する。
ホログラムは地面・壁・洞窟・建物を含む周囲の形をすべて表示する。箱の側面は地層の断面を示す。
箱は着用者と一緒に回り、視線方向は常に箱の奥を向く。
支柱付きのひし形が24ブロック内の生物を高さ付きで示す。白い矢印が着用者を示す。

## 見た目

- 小さなマップが出るとき、走査面が下から上へ走り、ブロックが層ごとに積み上がる。消えるときは一本の線に潰れる。
- 新しい敵対生物がマップに現れると、マーカーの外に赤い輪が広がり、小さく鳴る（同じ生物は 10 秒に一度、音は 1 秒に一度まで）。
- マップ上の敵対生物が倒れると、その場所に白い X が一瞬光る。
- 詳細表示を押している間、近くのプレイヤーにはバイザーの前に小さな青緑のワイヤーキューブが見える（三人称なら自分にも見える）。
- Mk.II のマップパネルは四隅に金色のマークが付く。

## 電力データ

| 項目 | 値 |
|---|---|
| 装着部位 | ヘルメット |
| 消費電力 | 10 EU/t（オン時） |
| 表示 | 量子ヘルメットのバイザーが必要 |

## 使用手順

1. ユニットを量子ヘルメットに取り付ける。
2. 装備コンソールを開く。
3. HUD配置をクリックする。
4. ホロマップパネルを空いた隅へドラッグする。
5. パネル上でスクロールしてサイズを決める。

## 注意

- 箱は10 tickごとにブロックを取り直す。

## Mk.II

Mk.II は **3D ホロテーブル** も投影する：コマンドホイールの「装備」でホロテーブルを選ぶか、戦術マップキー（初期状態は未割り当て）を長押しする（[小隊指揮](../wingman_command.md)を参照）。

## レシピ

<RecipesFor id="siteration:module/item_module_holomap" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_holomap_mk2" fallbackText="-" />
