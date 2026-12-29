# 图片识别密钥为可选配置。只读取本机文件的字面值，不执行文件内容。
if [[ -z "${KALULI_TEST_DB:-}" && -r "$HOME/.config/kaluli/vision.env" ]]; then
  while IFS= read -r line || [[ -n "$line" ]]; do
    case "$line" in
      DASHSCOPE_API_KEY=*) export DASHSCOPE_API_KEY="${DASHSCOPE_API_KEY-${line#*=}}" ;;
      DASHSCOPE_BASE_URL=*) export DASHSCOPE_BASE_URL="${DASHSCOPE_BASE_URL-${line#*=}}" ;;
    esac
  done < "$HOME/.config/kaluli/vision.env"
  unset line
fi
