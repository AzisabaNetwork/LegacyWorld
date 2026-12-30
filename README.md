# LegacyWorld

Paper 1.21.11 で、昔のバージョンのようなワールドを生成するプラグインです。

- **洞窟除去ワールド**: バニラ 1.21 の地形から、1.18 以降のノイズ洞窟(チーズ・スパゲッティ・ヌードル洞窟)だけを取り除きます。
- **1.15 ネザー**: 1.15.2 までのネザーを再現します。
- **1.15.2 地形ジェネレーター**: 1.15.2 と同じ地形を生成します。

## 必要環境

- Paper 1.21.11
- Java 21

## 導入

1. `LegacyWorld-<バージョン>-all.jar` を `plugins` に入れてサーバーを起動します。
2. 必要なら `plugins/LegacyWorld/config.yml` を編集し、サーバーを再起動します。

## ワールドの作り方

### 洞窟除去ワールドと 1.15 ネザー(推奨)

ワールドタイプ `AMPLIFIED` の中身を差し替える方式です。そのタイプで新しく作ったワールドだけが対象で、既存のワールドは変わりません。

| | Multiverse | 本プラグイン |
|---|---|---|
| 洞窟除去ワールド | `/mv create mining normal -t AMPLIFIED` | `/legacyworld create mining [シード]` |
| 1.15 ネザー | `/mv create mining_nether nether -t AMPLIFIED` | `/legacyworld create-nether mining_nether [シード]` |

`/legacyworld` には権限 `legacyworld.admin` が必要です(初期設定では OP のみ)。

差し替えたタイプ本来のワールド(アンプリファイド)は作れなくなります。差し替え先は `trim-caves.world-type` で `large_biomes` に変更できます。

### 1.15.2 地形ジェネレーター

Multiverse で `-g LegacyWorld` を付けるか、`bukkit.yml` で指定します。

```
/mv create old normal -g LegacyWorld
/mv create old_nether nether -g LegacyWorld
```

```yaml
worlds:
  old:
    generator: LegacyWorld
```

エンドに指定した場合はバニラのエンドになります。

## 1.15.2 との違い

同じシードで 1.15.2 と比べたときの一致の度合いです。

| | 地形 | 洞窟・地表 | 装飾・構造物 |
|---|---|---|---|
| ジェネレーター(オーバーワールド) | 一致 | 一致 | バニラ 1.21 |
| ジェネレーター(ネザー) | 一致 | 一致 | 位置は異なる |
| 1.15 ネザー | ほぼ一致 | 位置は異なる | 位置は異なる |

1.15 ネザーのバイオームは 1 種類で、構造物はネザー要塞だけです。1.16 で追加された鉱石類とモブは初期設定では出ません。

## 設定

| キー | 初期値 | 内容 |
|---|---|---|
| `trim-caves.enabled` | `true` | 洞窟除去ワールドを有効にする |
| `trim-caves.world-type` | `amplified` | 差し替えるワールドタイプ(`amplified` / `large_biomes`)。1.15 ネザーと共通 |
| `trim-caves.disable-ore-veins` | `false` | 鉄・銅の巨大鉱脈を止める |
| `trim-caves.remove-amethyst-geodes` | `true` | アメジストジオードを石に置き換える |
| `trim-caves.remove-below-zero` | `true` | Y<0 を削り、高さを Y=0..319 にする |
| `legacy-nether.enabled` | `true` | 1.15 ネザーを有効にする |
| `legacy-nether.modern-ores` | `false` | 古代の残骸・ネザー金鉱石・ブラックストーン・砂利の鉱脈も生成する |
| `legacy-nether.modern-mobs` | `false` | ピグリン・ストライダーも自然スポーンさせる |
| `carvers` | `true` | ジェネレーターで 1.15 の洞窟と渓谷を生成する |
| `vanilla-decorations` | `true` | ジェネレーターの装飾をバニラ 1.21 に任せる |
| `vanilla-structures` | `true` | ジェネレーターの構造物をバニラ 1.21 に任せる |
| `blocked-structures` | `trial_chambers`, `ancient_city` | 生成させない構造物 |

設定の変更はサーバーの再起動で反映されます。

## 注意

- 洞窟除去ワールドや 1.15 ネザーを作った後に、プラグインを外したり `enabled` を `false` にしたりすると、そのワールドは読み込めなくなります。
- `d458176` より前の版のジェネレーターで作ったオーバーワールドは、更新後に生成されるチャンクとの境目に段差ができます。

## ビルド

JDK 21 と Gradle が必要です。

```
gradle build
```

`build/libs/LegacyWorld-<バージョン>-all.jar` が生成されます。

## ライセンス

[GPLv3](LICENSE)
