vector<int> solve(int v) {
    const int coins[] = {1000, 500, 100, 50, 20, 10, 5, 2, 1};
    vector<int> out;
    for (int c : coins) {
        int k = v / c;
        v -= k * c;
        out.insert(out.end(), k, c);
    }
    return out;
}
