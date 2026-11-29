int solve(int n) {
    int total = 0;
    for (int x = 1; x <= n; x++)
        for (int t = x; t; t /= 10)
            if (t % 10 == 1) total++;
    return total;
}
