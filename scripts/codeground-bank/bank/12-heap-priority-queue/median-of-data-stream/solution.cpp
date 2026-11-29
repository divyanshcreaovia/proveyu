// order statistics with a Fenwick tree over the values (shifted to 1..2*10^4+1)
const int OFF = 10001, SZ = 20002;
int fw[SZ + 1];
void add(int i) { for (; i <= SZ; i += i & -i) fw[i]++; }
int kth(int k) {  // smallest index with prefix count >= k
    int pos = 0;
    for (int step = 1 << 15; step; step >>= 1)
        if (pos + step <= SZ && fw[pos + step] < k) { pos += step; k -= fw[pos]; }
    return pos + 1;
}
vector<int> solve(vector<int>& nums) {
    memset(fw, 0, sizeof fw);
    vector<int> out;
    int n = 0;
    for (int x : nums) {
        add(x + OFF);
        n++;
        int a = kth((n + 1) / 2) - OFF, b = kth(n / 2 + 1) - OFF;
        out.push_back(a + b);
    }
    return out;
}
