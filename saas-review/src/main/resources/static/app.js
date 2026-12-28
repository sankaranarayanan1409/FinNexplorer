// Plain JavaScript, no build step. Text from the server is only ever set as text, never as HTML.
const view = document.getElementById('view');
const message = document.getElementById('message');

function element(tag, text, attributes = {}) {
  const node = document.createElement(tag);
  if (text !== null && text !== undefined) node.textContent = text;
  Object.entries(attributes).forEach(([name, value]) => node.setAttribute(name, value));
  return node;
}

async function api(path, options = {}) {
  const token = sessionStorage.getItem('token');
  const headers = { ...options.headers };
  if (token) headers.Authorization = 'Bearer ' + token;
  const response = await fetch(path, { ...options, headers });
  const body = await response.json().catch(() => null);
  if (!response.ok) {
    throw new Error(body?.detail || 'Request failed (' + response.status + ')');
  }
  return body;
}

async function showServices() {
  const services = await api('/services');
  view.replaceChildren();
  for (const service of services) {
    view.append(element('h2', service.name));
    const list = element('ul');
    for (const plan of service.plans) {
      const item = element('li');
      item.append(element('a', plan.name, { href: '#plan/' + plan.id }));
      list.append(item);
    }
    view.append(list);
  }
}

async function showPlan(id) {
  const [plan, reviews] = await Promise.all([
    api('/plans/' + id),
    api('/plans/' + id + '/reviews'),
  ]);
  const score = plan.score === null ? 'No reviews yet' : plan.score + ' out of 5';
  view.replaceChildren(
    element('h2', plan.service + ' ' + plan.name),
    element('p', score + ' (' + plan.reviewCount + ' reviews)'),
  );
  for (const average of plan.attributeAverages) {
    view.append(element('p', average.name.replaceAll('_', ' ') + ': ' + average.average));
  }
  if (plan.whatCustomersSay.length > 0) {
    view.append(element('h3', 'What customers say'));
  }
  for (const theme of plan.whatCustomersSay) {
    const line = element('p', (theme.praise ? '+ ' : '- ') + theme.sentence
        + ' (' + theme.count + ' reviews) ');
    theme.reviewIds.forEach((reviewId, index) => {
      const link = element('a', '[' + (index + 1) + '] ', { href: location.hash });
      link.addEventListener('click', (event) => {
        event.preventDefault();
        // Only the latest reviews are on the page, so an older one may be missing.
        document.getElementById(reviewId)?.scrollIntoView();
      });
      line.append(link);
    });
    view.append(line);
  }
  for (const review of reviews) {
    const article = element('article', null, { id: review.id });
    article.append(
      element('strong', review.rating + ' / 5'),
      element('p', review.comment),
      element('small', review.proof + ', ' + review.postedOn),
    );
    view.append(article);
  }
}

async function route() {
  message.textContent = '';
  const [page, id] = location.hash.slice(1).split('/');
  try {
    if (page === 'plan') await showPlan(id);
    else await showServices();
  } catch (error) {
    message.textContent = error.message;
  }
}

const account = document.getElementById('account');
const upload = document.getElementById('upload');
const review = document.getElementById('review');
let receiptId = null;

function showForms() {
  const signedIn = sessionStorage.getItem('token') !== null;
  account.hidden = signedIn;
  upload.hidden = !signedIn;
}

function json(body) {
  return {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  };
}

// Runs a form's action and shows any refusal.
function onSubmit(form, action) {
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    message.textContent = '';
    try {
      await action(new FormData(form), event.submitter);
    } catch (error) {
      message.textContent = error.message;
    }
  });
}

onSubmit(account, async (data, button) => {
  const body = { email: data.get('email'), password: data.get('password') };
  if (button.name === 'register') body.phone = data.get('phone');
  const result = await api('/auth/' + button.name, json(body));
  sessionStorage.setItem('token', result.token);
  account.reset();
  showForms();
});

onSubmit(upload, async (data) => {
  const receipt = await api('/receipts', { method: 'POST', body: data });
  receiptId = receipt.id;
  upload.reset();
  review.hidden = false;
  // replaceState does not fire hashchange, which would clear the message below.
  history.replaceState(null, '', '#plan/' + receipt.planId);
  await route();
  message.textContent = 'Receipt accepted. You can review this plan now.';
});

onSubmit(review, async (data) => {
  await api('/reviews', json({
    receiptId,
    rating: Number(data.get('rating')),
    comment: data.get('comment') || null,
  }));
  review.hidden = true;
  review.reset();
  await route();
  message.textContent = 'Review posted.';
});

showForms();
window.addEventListener('hashchange', route);
route();
