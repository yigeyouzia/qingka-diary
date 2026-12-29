# 仅读取本机凭据文件里的两个变量，按字面值解析，不执行文件内容。
credentials="$HOME/.config/kaluli/mysql.env"
if [[ -r "$credentials" ]]; then
  while IFS= read -r line || [[ -n "$line" ]]; do
    case "$line" in
      KALULI_DB_USERNAME=*) export KALULI_DB_USERNAME="${KALULI_DB_USERNAME-${line#*=}}" ;;
      KALULI_DB_PASSWORD=*) export KALULI_DB_PASSWORD="${KALULI_DB_PASSWORD-${line#*=}}" ;;
    esac
  done < "$credentials"
  unset line
fi
: "${KALULI_DB_USERNAME:?请设置 MySQL 账号，见 README.md}"
: "${KALULI_DB_PASSWORD?请设置 MySQL 密码，见 README.md}"
