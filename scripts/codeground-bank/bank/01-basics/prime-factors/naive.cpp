vector<int> solve(int n) {
    vector<int> f;
    for (int i = 2; n > 1; i++)
        while (n % i == 0) { f.push_back(i); n /= i; }
    return f;
}
