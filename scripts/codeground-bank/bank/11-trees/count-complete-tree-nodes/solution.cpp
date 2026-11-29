// does the last level have a node at position idx (0-based, from the left)? h = number of edges to the last level
bool exists(TreeNode* root, int h, int idx) {
    int lo = 0, hi = (1 << h) - 1;
    TreeNode* n = root;
    for (int i = 0; i < h; i++) {
        int mid = lo + (hi - lo) / 2;
        if (idx <= mid) { n = n->left; hi = mid; }
        else { n = n->right; lo = mid + 1; }
    }
    return n != nullptr;
}

int solve(TreeNode* root) {
    if (!root) return 0;
    int h = 0;
    for (TreeNode* n = root->left; n; n = n->left) h++;
    if (h == 0) return 1;
    int lo = 0, hi = (1 << h) - 1;
    while (lo < hi) {                       // the last position that exists
        int mid = lo + (hi - lo + 1) / 2;
        if (exists(root, h, mid)) lo = mid; else hi = mid - 1;
    }
    return (1 << h) - 1 + lo + 1;
}
