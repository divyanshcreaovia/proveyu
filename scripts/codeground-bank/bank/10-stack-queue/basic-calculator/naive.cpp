long long flatEval(const string& s) {
    // numbers with +, - and spaces; runs of signs multiply ("3--5" is 3 + 5)
    long long res = 0;
    int sign = 1;
    size_t i = 0;
    while (i < s.size()) {
        char c = s[i];
        if (isdigit((unsigned char)c)) {
            long long v = 0;
            while (i < s.size() && isdigit((unsigned char)s[i])) v = v * 10 + (s[i++] - '0');
            res += sign * v;
            sign = 1;
            continue;
        }
        if (c == '-') sign = -sign;
        i++;
    }
    return res;
}

int solve(string s) {
    // replace the innermost parenthesis that closes first by its value, again and again
    while (true) {
        size_t close = 0;
        while (close < s.size() && s[close] != ')') close++;
        if (close == s.size()) break;
        size_t open = close;
        while (s[open] != '(') open--;
        long long v = flatEval(s.substr(open + 1, close - open - 1));
        s.replace(open, close - open + 1, to_string(v));
    }
    return (int)flatEval(s);
}
