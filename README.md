# Xime（曦码）Fork — 相对上游的主要改动

本仓库是 [ximeiorg/Xime](https://github.com/ximeiorg/Xime) 的个人 Fork。
完整功能与用法请看上游；这里只列本 Fork 的主要差异。

## 主要差异

### 默认布局对齐 fcitx5-android

26 键布局、键距/圆角、符号选择器等默认更接近 fcitx5。

<p align="center">
  <img src="docs/fork/layout_keyboard.png" width="360">
</p>

### 按应用中/英

可为每个应用设定默认中文或英文，并支持全局回落；手动切换在当前使用期间保持。

<p align="center">
  <img src="docs/fork/per_app_language.png" width="360">
</p>

### 内置方案改为雾凇拼音(定制)

首装即用 rime-ice；其它方案改从方案市场安装。

### 首装引导简化

单页启用流程，启用后自动弹出系统输入法选择器。

### 工具栏常驻

有候选时工具栏仍保留在底行，不再被候选行顶掉。

<p align="center">
  <img src="docs/fork/toolbar_with_candidates.png" width="360">
</p>

### 剪贴板编辑（对齐 fcitx5-android）

剪贴板面板长按条目可「编辑」：贴顶多行编辑页，保留换行；可保存回剪贴板历史或复制到系统剪贴板。移植自 [fcitx5-android](https://github.com/fcitx5-android/fcitx5-android) 的 `ClipboardEditActivity`。

<p align="center">
  <img src="docs/fork/clipboard_edit.png" width="360">
</p>

### 内置语法模型

首装默认启用搭配（collocation）语法模型：输入时根据前后文调整候选排序，让更自然的词组更容易排到前面。可在「方案与词库 → 语法模型」关闭、更换或调节参数。

模型文件来自 [Murchey/Xime-Gboardlike](https://github.com/Murchey/Xime-Gboardlike)（commit `a2e6421`，`XimeGboard.gram`），GPL-3.0。

### 备份广播

可用 `am broadcast` 触发完整备份；`path` 为保存目录，`name` 为固定文件名（已存在则替换）。

```sh
am broadcast \
  -a com.kingzcheung.xime.action.FULL_BACKUP \
  -p com.kingzcheung.xime \
  --es path "/storage/emulated/0/Download/Sync Folder/PCloud Sync/Backup" \
  --es name "xime_backup"
```

（adb 示例：在命令前加 `adb shell`。首次同名替换可能需要授予「所有文件访问权限」。）

## 下载

从本仓库 [Releases](https://github.com/codychen98/Xime/releases) 下载 APK（推荐 `arm64-v8a`）。  
签名与上游官方包不同，不能互相覆盖安装。

上游：https://github.com/ximeiorg/Xime · 许可证：GPL-3.0
