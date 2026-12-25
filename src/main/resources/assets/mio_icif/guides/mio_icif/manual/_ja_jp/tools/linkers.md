---
navigation:
  title: "接続ツール、設定カードとパワーユニット"
  icon: mio_icif:normal/item_freq
  parent: tools.md
  position: 9
item_ids:
  - mio_icif:normal/item_freq
  - mio_icif:normal/item_settings_card
  - mio_icif:item_electric_wireless_manager
  - mio_icif:item_tool_power_unit
  - mio_icif:item_tool_power_unit_small
---

# 接続ツール、設定カードとパワーユニット

## 周波数トランスミッター

<ItemLink id="mio_icif:normal/item_freq" /> は 2 台のテレポーターをペアにする：1 台目を右クリックし、次に 2 台目を右クリックする。空中を右クリックすると記録を消す。2 台は同じディメンションにあり、1 台目のチャンクが読み込まれている必要がある。2 台とも変更する権限が必要である。

## 電動無線マネージャー

<ItemLink id="mio_icif:item_electric_wireless_manager" /> は無線送電ノードのターゲットを設定する：

1. EU を貯めるブロックをスニーク右クリックし、ターゲットとして記録する。
2. 無線送電ノードを右クリックすると、ノードがターゲットへ送電を始める。

操作ごとに 10 EU を使う。ターゲットとノードは同じディメンションにある必要がある。ノードを変更するには、そのノードを変更する権限が必要である。

## 機械設定カード

<ItemLink id="mio_icif:normal/item_settings_card" /> は機械の設定を同じ種類の別の機械へ運ぶ。アイテム、エネルギー、流体、所有者、アクセス権はコピーしない。

1. 機械をスニーク右クリックして設定をコピーする。カードには 6 件まで記録できる。
2. 同じ種類の別の機械を見ると、変わる項目が画面に出る。
3. 右クリックして貼り付ける。

空中で右クリックするとカードが開く。ここでできること：

- 記録を選ぶ、名前を付ける、削除する。新しいコピーは名前の付いた記録を上書きしない。
- 貼り付けたくない行のチェックを外す。
- 「初期設定」を選び、機械を最初の設定に戻す。
- 2～16 ブロックの範囲を選ぶ。最初のクリックは範囲の枠と変わる機械の数を示すだけで、10 秒以内にもう一度クリックすると貼り付ける。一度に最大 256 台。変更する権限のない機械は飛ばす。
- 最後の貼り付けを元に戻す（最大 8 回）。

機械の画面では Ctrl+C で設定をコピー、Ctrl+V で貼り付け、Ctrl+Z で元に戻す。カードは要らない。

## パワーユニット

<ItemLink id="mio_icif:item_tool_power_unit" /> と <ItemLink id="mio_icif:item_tool_power_unit_small" /> は電動ツールのクラフト素材である。クラフト時に電力は完成品へ引き継がれる。
