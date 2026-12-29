if [[ -n "${KALULI_JAVA_HOME:-}" ]]; then
  export JAVA_HOME="$KALULI_JAVA_HOME"
elif [[ "$(uname -s)" == Darwin ]]; then
  JAVA_HOME=$(/usr/libexec/java_home -v 21 -F)
  export JAVA_HOME
fi
if [[ -n "${JAVA_HOME:-}" ]]; then
  export PATH="$JAVA_HOME/bin:$PATH"
fi
