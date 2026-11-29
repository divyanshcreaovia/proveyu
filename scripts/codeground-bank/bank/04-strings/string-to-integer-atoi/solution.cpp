int solve(string s) {
    size_t i = 0, n = s.size();
    while (i < n && s[i] == ' ') i++;
    bool neg = false;
    if (i < n && (s[i] == '+' || s[i] == '-')) { neg = s[i] == '-'; i++; }
    int result = 0;
    while (i < n && isdigit((unsigned char)s[i])) {
        int d = s[i] - '0';
        if (!neg && (result > (INT_MAX - d) / 10)) return INT_MAX;
        if (neg && (result < (INT_MIN + d) / 10)) return INT_MIN;
        // careful bound: result * 10 - d >= INT_MIN
        if (neg) result = result * 10 - d; else result = result * 10 + d;
        i++;
    }
    return result;
}
