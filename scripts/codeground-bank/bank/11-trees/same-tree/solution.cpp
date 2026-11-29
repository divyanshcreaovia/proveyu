bool solve(TreeNode* p, TreeNode* q) {
    if (!p || !q) return p == q;
    return p->val == q->val && solve(p->left, q->left) && solve(p->right, q->right);
}
