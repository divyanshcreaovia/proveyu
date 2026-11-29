int post_i;
int where[3001];

TreeNode* build(vector<int>& post, int lo, int hi) {
    if (lo > hi) return nullptr;
    TreeNode* node = new TreeNode(post[post_i--]);
    int m = where[node->val];
    node->right = build(post, m + 1, hi);
    node->left = build(post, lo, m - 1);
    return node;
}

TreeNode* solve(vector<int>& inorder, vector<int>& postorder) {
    for (int i = 0; i < (int) inorder.size(); i++) where[inorder[i]] = i;
    post_i = (int) postorder.size() - 1;
    return build(postorder, 0, (int) inorder.size() - 1);
}
