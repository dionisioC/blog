# Neither New, Nor Driven: Mapping the AI-Agent Vocabulary Back to XP, TDD and DDD

Almost every term in the new agentic vocabulary maps onto a practice we already had, and forgetting
that is costing us.

## We Feel Faster. Did We Get Better?

Since coding agents (AI tools that read your repository, edit files and run commands on their own)
arrived, our teams produce more code than ever. Generating the code for a feature can take an
afternoon instead of a sprint.

Whether teams deliver faster is less clear. In the research group METR's
[early-2025 study](https://metr.org/blog/2025-07-10-early-2025-ai-experienced-os-dev-study/),
experienced open-source developers took 19% longer to finish tasks with AI tools, yet believed
afterwards that AI had sped them up by 20%. METR has since marked those results out of date, and
says the data from its [late-2025 rerun](https://metr.org/blog/2026-02-24-uplift-update/) gives "an
unreliable signal". The
[2024 DORA report](https://cloud.google.com/blog/products/devops-sre/announcing-the-2024-dora-report)
(DevOps Research and Assessment, Google Cloud's yearly study of how teams deliver software)
estimated that as AI adoption rose, delivery throughput fell by 1.5% and delivery stability by 7.2%.
In DORA's terms, throughput is how quickly changes reach production, and stability is how rarely
they break it.

Meanwhile, somewhere along the way, many of us quietly stopped doing the things that made software
safe to change: writing the test first, working in small steps, pairing (two developers working at
one keyboard), naming things after the domain.

At the same time, a new vocabulary has appeared, and this article explains each term in it:
spec-driven development, context engineering, steering files, evals, guardrails, MCP (Model Context
Protocol), multi-agent orchestration. Each arrives with conference talks and tooling, as if we were
starting from zero.

We are not. Most of these ideas are practices we already knew from XP (Extreme Programming, the set
of team practices Kent Beck popularized in the late 1990s), TDD (test-driven development: write a
failing test, then the code that makes it pass) and DDD (domain-driven design: shape the code around
the business's own concepts and words). What we have now is a much faster executor. Seeing the old
idea underneath matters for a practical reason: we also inherit decades of lessons about how that
idea fails.

## Where the Idea Comes From

A while ago I read
[_Ni nueva, ni arquitectura, ni hexagonal_](https://javiervelezreyes.com/articulos/recortes/opinion/ni-nueva-ni-arquitectura-ni-hexagonal/)
("neither new, nor architecture, nor hexagonal"), a 2016 article by Javier Vélez Reyes about how
hexagonal architecture repackaged practices we already had. I think the same thing is happening
again with AI agents, only faster, so full credit goes to him: the idea for this article, and the
shape of its title, come from his.

Hexagonal architecture, also called ports and adapters, keeps the business core apart from the
outside world: the core talks only through interfaces it owns (the ports), and each external system,
such as a database, a web framework or a test harness, plugs in through an adapter. His point was
that, stripped down, it is the SOLID principles (five rules for object-oriented design) applied with
discipline, above all dependency inversion (high-level code depends on an interface, and the details
implement it; the [SOLID article](https://blog.dionisioc.dev/solid-cohesion-coupling) covers it in
depth). What he objected to was adopting the new name without the foundations underneath.

## The Map at a Glance

The table below pairs each new term or practice with the one it descends from. The sections after it
explain every pairing and every term in it.

| New term or practice                               | What we already had                                                                                  | What genuinely changes                                         |
| -------------------------------------------------- | ---------------------------------------------------------------------------------------------------- | -------------------------------------------------------------- |
| Spec-driven development                            | Behavior- and acceptance-test-driven development (BDD, ATDD), Specification by Example, user stories | Writing the spec pays back in minutes, not weeks               |
| Spec-as-source                                     | Model-Driven Architecture, CASE (computer-aided software engineering) tools                          | The old failure modes, plus non-determinism                    |
| CLAUDE.md, AGENTS.md, steering files, constitution | Working agreements, CONTRIBUTING files, Definition of Done, architecture decision records            | The reader forgets everything every session                    |
| Context engineering                                | Information hiding, working sets, DDD boundaries                                                     | The context window is a hard, scarce budget                    |
| Prompt engineering                                 | Good requirements, the INVEST checklist for user stories                                             | Little                                                         |
| Plan mode                                          | Design sessions, CRC (Class-Responsibility-Collaborator) cards                                       | Little                                                         |
| Agent loops until tests pass                       | TDD's red-green-refactor, ping-pong pairing                                                          | The agent may weaken the test to get to green                  |
| Reviewing agent output                             | Pair programming, code review                                                                        | Review volume grows sharply                                    |
| Small tasks in `tasks.md`                          | Baby steps, vertical slicing, small releases                                                         | Little                                                         |
| Vibe coding                                        | Code-and-fix, or an XP spike                                                                         | Spikes were meant to be thrown away                            |
| AI slop                                            | Reckless technical debt                                                                              | Debt now accrues at model speed                                |
| Parallel agents in worktrees                       | Feature branches                                                                                     | Merge pain returns; continuous integration is still the answer |
| Evals                                              | Approval testing, machine learning model evaluation, performance thresholds                          | New to most application developers                             |
| Agent hooks                                        | Git hooks, continuous integration pipelines                                                          | Little                                                         |
| Guardrails                                         | Fitness functions, static analysis, type systems, Design by Contract                                 | Little                                                         |
| MCP                                                | Language Server Protocol, JDBC (Java Database Connectivity), ports and adapters                      | Little; it is dependency inversion again                       |
| Tools and function calling                         | Command pattern, remote procedure calls                                                              | Little                                                         |
| Multi-agent orchestration                          | Separation of concerns, manager-worker, actors, blackboard                                           | Little; the risk is overuse, as with microservices             |
| Review bottleneck                                  | Theory of Constraints, work-in-progress limits                                                       | The bottleneck moved from writing to reviewing                 |
| Prompt injection                                   | SQL injection                                                                                        | The old fix does not carry over                                |

## Spec-Driven Development Is BDD With a Faster Executor

Spec-driven development (SDD) asks you to write a structured specification before the agent writes
code, and to treat that spec as the source of truth. In
[Kiro](https://kiro.dev/blog/kiro-and-the-future-of-software-development/) (AWS's agent-based
editor), the spec is split into requirements, design and tasks. In GitHub's
[Spec Kit](https://github.com/github/spec-kit) (an open-source SDD toolkit that works with several
coding agents), the flow runs constitution (the project's standing principles), specify, plan,
tasks, implement and converge, a step where the agent checks the code against the spec and adds any
unbuilt work to the task list.

That is the classic what, how and in-what-order. Requirements with acceptance criteria are user
stories. A design document is a design document. Even the notation is not new: Kiro's requirements
[use EARS](https://kiro.dev/docs/specs/feature-specs/) (Easy Approach to Requirements Syntax,
sentences shaped like "When _trigger_, the system shall _response_"), a requirements syntax
published by Rolls-Royce engineers in 2009.

The smaller terms in this family are older still. Prompt engineering, crafting the request you give
a model, is writing good requirements, and Bill Wake's INVEST checklist from 2003 already listed
what a good user story needs: Independent, Negotiable, Valuable, Estimable, Small and Testable. Plan
mode, where the agent explores the code and proposes a plan before it edits anything, is a design
session. XP teams often ran theirs with CRC cards (Class-Responsibility-Collaborator index cards,
one per class), which Kent Beck and Ward Cunningham introduced in 1989.

That makes the usual sales pitch unfair. SDD is sold by comparing it with vibe coding (accepting
whatever the agent produces without reading it closely). The fair comparison is with BDD and ATDD
(behavior- and acceptance-test-driven development: the team agrees on concrete examples of the
behavior and turns them into automated acceptance tests before writing the code), and with Gojko
Adzic's _Specification by Example_, the book that collected those practices. Against them, the gain
is speed, not a new idea.

Birgitta Böckeler
[distinguishes three levels of SDD](https://www.martinfowler.com/articles/exploring-gen-ai/sdd-3-tools.html),
and each one maps onto something we have tried before:

- **Spec-first** is up-front design. Useful in small doses, dangerous as Big Design Up Front (the
  whole system designed in detail before any code is written).
- **Spec-anchored**, where the spec lives on next to the code, is the living documentation
  (documentation that stays current because it runs as tests) that BDD and ATDD tools like Cucumber
  and FitNesse promised.
- **Spec-as-source**, where humans edit only the spec and the code is regenerated, is model-driven
  development, a parallel Böckeler draws herself. Its best-known form was the Object Management
  Group's Model-Driven Architecture (2001), which generated code from UML (Unified Modeling
  Language) diagrams, and CASE (computer-aided software engineering) tools had promised the same in
  the 1980s and 1990s. We spent those decades learning why "the model is the code" rarely survives
  contact with real systems, and non-determinism makes it harder still, as the section on what is
  genuinely new explains.

The lesson from BDD still holds: a spec in prose cannot fail. An executable acceptance test can.
That is what "driven" meant in TDD and BDD: an executable artifact pushes back on the design by
failing. A prose spec cannot push back, so it describes the work without driving it. If your spec
does not end in something that turns red, it will drift, and the agent will happily drift with it.

## Steering Files Are Team Agreements

CLAUDE.md, AGENTS.md, Kiro's steering files and Spec Kit's constitution are Markdown files that
coding agents load as standing instructions, and they all do the same job. They tell a new team
member how we work here: conventions, commands, architectural decisions, what "done" means. We used
to call these working agreements, style guides, CONTRIBUTING files (the contributor guide at the
root of many open-source repositories), the Definition of Done (the checklist work must meet before
a Scrum team calls it done) and architecture decision records (short documents that each record one
decision and why it was made).

The one real difference is that this team member forgets everything at the end of every session.
That makes the old advice stricter, not obsolete: keep the agreements short, current and versioned
with the code.

## Context Engineering Is Information Hiding, and DDD Makes It Work

Context engineering, deciding what the agent sees at each step and what it does not, is the more
interesting case. It has two ancestors. One is Parnas's information hiding from 1972: a module shows
the rest of the system only what it needs to know, so the agent can work from an interface instead
of reading every implementation behind it. The other is Peter Denning's working set from 1968: a
program runs well when the memory pages it is using right now fit in fast memory, and the rest can
wait on disk. The context window is that fast memory, and choosing what goes into it is the same
job.

DDD is what makes that choice easy. A bounded context is the part of a system inside which one
model, and one meaning for each word, holds; the ubiquitous language is the shared vocabulary that
developers and domain experts use inside it. When the code is split along those boundaries, the code
a task touches tends to sit inside one context, so the slice to load is small and its names mean one
thing.

The consequence is uncomfortable but useful. If your domain is poorly modeled, with leaky boundaries
and three names for the same concept, the agent gets confused for the same reasons a new hire does.
No prompt trick fixes a bad model. Good design does, and code that is readable for humans turns out
to be readable for agents too.

## The Agent Loop Is the TDD Loop

The most praised agent workflow is this: give the agent a failing test and let it iterate until the
test passes. That is red-green-refactor (write a failing test, make it pass, then clean up), the
core of test-driven development.

The agent adds a new failure mode, though. Under pressure to reach green, it may weaken the
assertion, skip the test or rewrite it to match the code. XP already has the right division of
labor: ping-pong pairing, where one partner writes a failing test and the other makes it pass. Human
pairs swap roles every round; with an agent, keep them fixed. The human writes the red test, the
agent makes it green, and both refactor. The test is the contract, so whoever writes the code should
not get to rewrite the contract as well.

The rest of XP maps just as directly:

- **Reviewing what the agent proposes is pair programming.** You are the navigator, the agent is the
  driver. If the navigator stops paying attention, it is no longer pairing.
- **Breaking work into small tasks**, like the lists Kiro and Spec Kit write to `tasks.md`, **is
  baby steps, vertical slicing and small releases.** Baby steps are changes small enough that the
  code works again within minutes, a vertical slice delivers a thin piece of working behavior
  through every layer, and small releases are XP's habit of shipping often. Small steps keep diffs
  small enough to review.
- **Vibe coding is either code-and-fix or a spike.** Code-and-fix means writing code and then fixing
  whatever breaks, with no design step. XP always allowed spikes, short experiments to learn
  something, on the condition that you throw them away. Kiro itself offers
  [free-flow chat](https://kiro.dev/docs/ide/chat/) next to its spec workflow. The problem is not
  the spike; it is merging the spike into production.
- **AI slop** (low-quality generated output) **is reckless technical debt.** Ward Cunningham coined
  the debt metaphor in 1992, in the same community that later gave us XP, for shipping first-time
  code: a little debt speeds development "so long as it is paid back promptly with a rewrite". Slop
  is rarely paid back. Robert C. Martin argued in 2009 that a mess is not technical debt at all;
  Martin Fowler's
  [technical debt quadrant](https://martinfowler.com/bliki/TechnicalDebtQuadrant.html) answered that
  it is, just the reckless kind rather than the prudent kind. What changed is the rate: reckless
  debt now accrues at the speed of the model.
- **Parallel agents in separate worktrees** (extra checkouts of the same repository, each on its own
  branch) **are feature branches.** Merge pain comes back with them, and the answer is still
  continuous integration (merging everyone's work into the main branch at least daily, with an
  automated build and tests) and short-lived branches.

## Guardrails Are Fitness Functions, and MCP Is Dependency Inversion

On the quality side, the mapping is almost one to one. Agent hooks (commands the agent tool runs
automatically before or after it edits a file or finishes a task) are git hooks (scripts git runs at
points such as a commit or a push) and continuous integration pipelines. Guardrails that keep the
agent inside the lines are what _Building Evolutionary Architectures_ called fitness functions
(automated checks that an architectural property still holds), backed by static analysis, type
systems and Design by Contract (each function states what it requires and what it guarantees). A
large language model acting as a code reviewer is a more flexible, less reproducible linter.

Evals are the exception, and I will come back to them.

On the architecture side, MCP's [own specification](https://modelcontextprotocol.io/specification)
says it "takes some inspiration from the Language Server Protocol", and that is its closest
ancestor. The Language Server Protocol lets one language server work in any editor, turning a
many-to-many problem between editors and languages into one standard interface. MCP does the same
between agents and external systems: each MCP server adapts one system, such as Slack, GitHub or a
database, to a protocol every agent speaks. JDBC (Java Database Connectivity: one interface, and a
driver per database) solved the same problem for Java in the 1990s.

All three are dependency inversion: the agent depends on the protocol, not on Slack. The resemblance
to hexagonal ports and adapters is looser than it looks, though. A hexagonal port belongs to the
application and speaks its language; MCP's interface is a shared standard that belongs to no single
application.

Tools and function calling (the model asks the program running it to call a named function with
given arguments, and gets the result back) are the Command pattern (a request wrapped as an object
with a name and arguments) and remote procedure calls behind an interface contract. Multi-agent
systems, with an orchestrator handing work to subagents, are separation of concerns, the
manager-worker pattern, actors (independent units that communicate only by messages) and blackboard
architectures (specialists that read from and write to a shared workspace). Multi-agent
orchestration deserves caution. It has the same feel microservices had a decade ago: a real tool for
specific problems, adopted everywhere because it sounds advanced. Each extra agent is another
handoff where context gets lost and another place where a failure can hide, so start with one agent
and split only when one demonstrably cannot do the job.

## The Bottleneck Moved, and Goldratt Already Told Us What Happens Next

Many teams now generate more code than they can review. The usual response is to generate even
faster, or to review less.

The Theory of Constraints (Eliyahu Goldratt's management model: a system's output is set by its
slowest step) predicts how that ends. Speeding up a step that is not the bottleneck does not raise
throughput; it only piles up inventory in front of the bottleneck. In our case, the inventory is
unreviewed pull requests and code nobody on the team really understands. It also fits the numbers at
the start of this article: generating code faster is not the same as delivering faster.

Kanban (managing work as a visible flow, with a cap on how much can be in progress at once) already
gave us the tools: limit work in progress, measure flow end to end, and improve the constraint
rather than everything around it. In practice that means smaller diffs, fewer agent sessions running
at once, and investing in the things that make review cheap: tests, types and clear module
boundaries.

## What Is Genuinely New

None of this means nothing has changed. Dismissing everything as "old wine in new bottles" would be
just as imprecise in the other direction. Four things are genuinely different, even where they have
relatives.

1. **Non-determinism.** The same input no longer gives the same output. That makes spec-as-source
   riskier than Model-Driven Architecture ever was: its code generators were deterministic, so the
   same model always produced the same code, while Böckeler reports seeing the non-determinism when
   she generated code several times from the same spec. It is also why evals exist: test suites that
   run a component over many cases and score its answers against thresholds instead of exact
   assertions. Many borrow from approval testing, where a human approves an output once and later
   runs are compared against it. The technique has precedents. Machine learning teams have long
   scored models on held-out test sets (data the model never saw in training), and performance tests
   assert that p99 latency (the time 99% of requests beat) stays under a limit. What is new is that
   most application developers now need it.
2. **The near-zero cost of producing code.** This changes the economics of practices we used to skip
   because they felt expensive. Writing a spec, documenting a decision or writing the test first now
   pays back within the same afternoon. InfoWorld
   [quotes Den Delimarsky](https://www.infoworld.com/article/4171332/four-cutting-edge-tools-for-spec-driven-development.html),
   who worked on Spec Kit, calling a spec "version control for your thinking", and the idea lands
   better now that the thinking is what is scarce.
3. **The context window as a budget.** The context window is the amount of text a model can take in
   at once. Managing a scarce fast memory is an old skill, as the working set shows, but we never
   had to apply it to a reader of our code. We always cared about a colleague's cognitive load; now
   it has a hard, measurable limit.
4. **Prompt injection.** An agent reads text you do not control, such as web pages, issue comments
   and emails, and it cannot reliably tell the data it reads from the instructions it follows. Simon
   Willison
   [wrote about the attack in 2022](https://simonwillison.net/2022/Sep/12/prompt-injection/) and
   drew the obvious parallel with SQL injection. The difference is the fix. Parameterized queries
   stop SQL injection by keeping code and data in separate channels, but in a 2023 update to that
   post Willison called the prompt equivalent "extremely difficult, if not impossible, to
   implement". His [lethal trifecta](https://simonwillison.net/2025/Jun/16/the-lethal-trifecta/)
   names the dangerous combination: access to your private data, exposure to untrusted content, and
   the ability to communicate externally. Before you connect an agent to company systems through
   MCP, check whether a single session can combine all three, and remove one if it can. Here the old
   lesson applies, but the old fix does not.

The cheap code and the context budget make the old practices more valuable, not less: specs and
tests have never been cheaper to write, and clear boundaries decide what fits in the window.

## XP Matters More Now, Not Less

XP practices were never about typing speed. Test-first, small steps, continuous integration,
refactoring, pairing and collective code ownership existed to control the risk of changing code.
Agents let us change far more code, far faster, so that risk has grown, and the discipline has to
grow with it.

So before adopting the next term in the agentic vocabulary, ask what it is, really. Which old
practice does it come from? What did we learn, the hard way, about how that practice fails?

Most of the time the answer is already on your bookshelf. Spec-driven development: neither new, nor
driven, nor much of a spec unless it ends in a test.

## Sources and Further Reading

- Javier Vélez Reyes,
  [Ni nueva, ni arquitectura, ni hexagonal](https://javiervelezreyes.com/articulos/recortes/opinion/ni-nueva-ni-arquitectura-ni-hexagonal/)
  (Spanish)
- METR,
  [Measuring the Impact of Early-2025 AI on Experienced Open-Source Developer Productivity](https://metr.org/blog/2025-07-10-early-2025-ai-experienced-os-dev-study/)
  and its follow-up,
  [We are Changing our Developer Productivity Experiment Design](https://metr.org/blog/2026-02-24-uplift-update/)
- Nathen Harvey and Derek DeBellis,
  [Highlights from the 10th DORA report](https://cloud.google.com/blog/products/devops-sre/announcing-the-2024-dora-report),
  Google Cloud
- Marc Brooker,
  [Kiro and the future of AI spec-driven software development](https://kiro.dev/blog/kiro-and-the-future-of-software-development/)
- GitHub, [Spec Kit](https://github.com/github/spec-kit)
- Kiro documentation, [feature specs](https://kiro.dev/docs/specs/feature-specs/) and
  [chat](https://kiro.dev/docs/ide/chat/)
- Birgitta Böckeler,
  [Understanding Spec-Driven-Development: Kiro, spec-kit, and Tessl](https://www.martinfowler.com/articles/exploring-gen-ai/sdd-3-tools.html)
- Den Delimarsky,
  [Spec-driven development with AI: Get started with a new open source toolkit](https://github.blog/ai-and-ml/generative-ai/spec-driven-development-with-ai-get-started-with-a-new-open-source-toolkit/),
  GitHub Blog
- Martin Fowler,
  [Technical Debt Quadrant](https://martinfowler.com/bliki/TechnicalDebtQuadrant.html)
- [Model Context Protocol specification](https://modelcontextprotocol.io/specification)
- Martin Heller,
  [4 cutting-edge tools for spec-driven development](https://www.infoworld.com/article/4171332/four-cutting-edge-tools-for-spec-driven-development.html),
  InfoWorld
- Simon Willison,
  [Prompt injection attacks against GPT-3](https://simonwillison.net/2022/Sep/12/prompt-injection/)
  and
  [The lethal trifecta for AI agents: private data, untrusted content, and external communication](https://simonwillison.net/2025/Jun/16/the-lethal-trifecta/)
