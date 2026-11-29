int solve(int n) {
    long long written = 0;
    for (long long x = 1; ; x++) {
        int len = 0;
        for (long long t = x; t; t /= 10) len++;
        if (written + len >= n) {
            int pos = (int)(n - written - 1);
            string s = to_string(x);
            return s[pos] - '0';
        }
        written += len;
    }
}
