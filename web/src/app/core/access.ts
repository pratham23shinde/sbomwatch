/**
 * What this console is allowed to do. There is no sign-in yet, so the console runs with
 * the writer role. The server still checks the key on every call: the dev proxy attaches it
 * (proxy.conf.js), so the key never reaches the browser. When sign-in returns, replace this
 * constant with the roles the server reports for the signed-in user.
 */
export const CONSOLE_CAN_WRITE = true;
