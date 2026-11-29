int val(char c) {
    switch (c) {
        case 'I': return 1; case 'V': return 5; case 'X': return 10; case 'L': return 50;
        case 'C': return 100; case 'D': return 500; default: return 1000;
    }
}

int solve(string s) {
    int total = 0, prev = 0;
    for (int i = (int) s.size() - 1; i >= 0; i--) {
        int v = val(s[i]);
        if (v < prev) total -= v;
        else total += v;
        prev = max(prev, v);
    }
    return total;
}
