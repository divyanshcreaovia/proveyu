int solve(string s) {
    // signs[k]: the sign that applies to everything inside the k-th open parenthesis level
    vector<int> signs = {1};
    long long result = 0;
    int sign = 1;
    size_t i = 0, n = s.size();
    while (i < n) {
        char c = s[i];
        if (isdigit((unsigned char)c)) {
            long long v = 0;
            while (i < n && isdigit((unsigned char)s[i])) v = v * 10 + (s[i++] - '0');
            result += sign * v;
            continue;
        }
        if (c == '+') sign = signs.back();
        else if (c == '-') sign = -signs.back();
        else if (c == '(') signs.push_back(sign);
        else if (c == ')') signs.pop_back();
        i++;
    }
    return (int)result;
}
