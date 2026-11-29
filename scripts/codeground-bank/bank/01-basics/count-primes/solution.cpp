int solve(int n) {
    if (n < 2) return 0;
    vector<char> comp(n + 1, 0);
    int count = 0;
    for (long long i = 2; i <= n; i++) {
        if (comp[i]) continue;
        count++;
        for (long long j = i * i; j <= n; j += i) comp[j] = 1;
    }
    return count;
}
